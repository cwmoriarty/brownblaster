import Foundation
import Network
import Observation
import Security

private struct CastStatePayload: Encodable, Sendable {
    let type = "STATE"
    let isPlaying: Bool
    let volume: Float
    let bandGains: [Float]
    let remainingSeconds: Int
}

private struct CastWireMessage: Sendable {
    let sourceId: String
    let destinationId: String
    let namespace: String
    let payloadUTF8: String

    func encodeFramed() -> Data {
        var body = Data()
        // field 1: protocol_version = 0 (CASTV2_1_0)
        body.append(contentsOf: [0x08, 0x00])
        appendStringField(2, sourceId, to: &body)
        appendStringField(3, destinationId, to: &body)
        appendStringField(4, namespace, to: &body)
        // field 5: payload_type = 0 (STRING)
        body.append(contentsOf: [0x28, 0x00])
        appendStringField(6, payloadUTF8, to: &body)

        var lenBE = UInt32(body.count).bigEndian
        var framed = Data(bytes: &lenBE, count: 4)
        framed.append(body)
        return framed
    }

    static func decode(from data: Data) -> CastWireMessage? {
        var idx = data.startIndex
        var sourceId = ""
        var destinationId = ""
        var namespace = ""
        var payloadUTF8 = ""

        while idx < data.endIndex {
            guard let tag = readVarint(from: data, index: &idx) else { return nil }
            let fieldNumber = tag >> 3
            let wireType = tag & 0x07

            switch wireType {
            case 0: // varint
                guard readVarint(from: data, index: &idx) != nil else { return nil }
            case 2: // length-delimited
                guard let len = readVarint(from: data, index: &idx) else { return nil }
                let count = Int(len)
                guard idx + count <= data.endIndex else { return nil }
                let slice = data[idx..<(idx + count)]
                idx += count
                if let str = String(data: slice, encoding: .utf8) {
                    switch fieldNumber {
                    case 2: sourceId = str
                    case 3: destinationId = str
                    case 4: namespace = str
                    case 6: payloadUTF8 = str
                    default: break
                    }
                }
            default:
                return nil
            }
        }
        return CastWireMessage(
            sourceId: sourceId,
            destinationId: destinationId,
            namespace: namespace,
            payloadUTF8: payloadUTF8
        )
    }

    private func appendStringField(_ field: UInt64, _ value: String, to out: inout Data) {
        let bytes = Data(value.utf8)
        appendVarint((field << 3) | 2, to: &out)
        appendVarint(UInt64(bytes.count), to: &out)
        out.append(bytes)
    }

    private func appendVarint(_ value: UInt64, to out: inout Data) {
        var v = value
        while true {
            if v < 0x80 {
                out.append(UInt8(v))
                return
            }
            out.append(UInt8((v & 0x7F) | 0x80))
            v >>= 7
        }
    }

    private static func readVarint(from data: Data, index: inout Data.Index) -> UInt64? {
        var result: UInt64 = 0
        var shift: UInt64 = 0
        while index < data.endIndex {
            let byte = data[index]
            index += 1
            result |= UInt64(byte & 0x7F) << shift
            if (byte & 0x80) == 0 {
                return result
            }
            shift += 7
            if shift >= 64 { return nil }
        }
        return nil
    }
}

@Observable
@MainActor
final class GoogleCastProvider: CastDeviceProviding {
    static let customNamespace = "urn:x-cast:com.cwmoriarty.brownblaster"
    private static let connectionNS = "urn:x-cast:com.google.cast.tp.connection"
    private static let heartbeatNS = "urn:x-cast:com.google.cast.tp.heartbeat"
    private static let receiverNS = "urn:x-cast:com.google.cast.receiver"
    private static let senderId = "sender-0"
    private static let receiverId = "receiver-0"

    let isAvailable: Bool = true
    private(set) var isConnected: Bool = false
    private(set) var connectedDeviceName: String? = nil
    private(set) var discoveredDevices: [CastDevice] = []
    private(set) var statusMessage: String = "Scanning local Wi-Fi for Chromecast devices…"

    var onConnectionChanged: (@MainActor (Bool) -> Void)?

    private let networkQueue = DispatchQueue(label: "com.cwmoriarty.brownblaster.cast")
    private var browser: NWBrowser?
    private var endpointsByID: [String: NWEndpoint] = [:]
    private var connection: NWConnection?
    private var transportId: String?
    private var requestId: Int = 1
    private var heartbeatTask: Task<Void, Never>?
    private var pendingState: CastStatePayload?
    private var lastStateSendTime: Date = .distantPast
    private var throttleTask: Task<Void, Never>?

    private var castAppID: String {
        (Bundle.main.object(forInfoDictionaryKey: "BrownBlasterCastAppID") as? String ?? "")
            .trimmingCharacters(in: .whitespacesAndNewlines)
    }

    func startDiscovery() {
        if browser != nil { return }

        let params = NWParameters.tcp
        params.includePeerToPeer = true
        let descriptor = NWBrowser.Descriptor.bonjourWithTXTRecord(type: "_googlecast._tcp", domain: nil)
        let newBrowser = NWBrowser(for: descriptor, using: params)

        newBrowser.stateUpdateHandler = { [weak self] state in
            Task { @MainActor [weak self] in
                guard let self else { return }
                switch state {
                case .ready:
                    if self.discoveredDevices.isEmpty {
                        self.statusMessage = "No Chromecast devices found on this Wi-Fi network"
                    }
                case .failed:
                    self.statusMessage = "Allow Local Network access in Settings to discover Cast devices"
                default:
                    break
                }
            }
        }

        newBrowser.browseResultsChangedHandler = { [weak self] results, _ in
            var devices: [CastDevice] = []
            var endpoints: [String: NWEndpoint] = [:]

            for result in results {
                var id = ""
                var friendlyName = ""
                var modelName = "Google Cast"

                if case let .bonjour(txt) = result.metadata {
                    id = txt["id"] ?? ""
                    friendlyName = txt["fn"] ?? ""
                    modelName = txt["md"] ?? "Google Cast"
                }

                if case let .service(name, _, _, _) = result.endpoint {
                    if id.isEmpty { id = name }
                    if friendlyName.isEmpty { friendlyName = name }
                }

                guard !id.isEmpty else { continue }
                devices.append(CastDevice(id: id, name: friendlyName, modelName: modelName))
                endpoints[id] = result.endpoint
            }

            devices.sort { $0.name.localizedCaseInsensitiveCompare($1.name) == .orderedAscending }
            let foundDevices = devices
            let foundEndpoints = endpoints
            Task { @MainActor [weak self] in
                guard let self else { return }
                self.endpointsByID = foundEndpoints
                self.discoveredDevices = foundDevices
                if foundDevices.isEmpty {
                    self.statusMessage = "No Chromecast devices found on this Wi-Fi network"
                } else {
                    self.statusMessage = "\(foundDevices.count) Cast device\(foundDevices.count == 1 ? "" : "s") available"
                }
            }
        }

        browser = newBrowser
        newBrowser.start(queue: networkQueue)
    }

    func connect(to device: CastDevice) {
        let appID = castAppID
        guard !appID.isEmpty else {
            statusMessage = "Set BrownBlasterCastAppID in Info.plist (registered to https://cast.brownblaster.app/)"
            return
        }
        guard let endpoint = endpointsByID[device.id] else {
            statusMessage = "Selected Cast device is no longer reachable"
            return
        }

        disconnect()
        statusMessage = "Connecting to \(device.name)…"

        let tlsOptions = NWProtocolTLS.Options()
        sec_protocol_options_set_verify_block(
            tlsOptions.securityProtocolOptions,
            { _, _, completion in
                // Chromecast devices present local self-signed peer certificates on port 8009.
                completion(true)
            },
            networkQueue
        )

        let tcpOptions = NWProtocolTCP.Options()
        tcpOptions.connectionTimeout = 8
        let params = NWParameters(tls: tlsOptions, tcp: tcpOptions)

        let conn = NWConnection(to: endpoint, using: params)
        connection = conn

        conn.stateUpdateHandler = { [weak self] state in
            Task { @MainActor [weak self] in
                guard let self else { return }
                switch state {
                case .ready:
                    self.sendConnect(to: Self.receiverId)
                    self.sendLaunch(appID: appID)
                    self.startHeartbeat()
                    self.receiveNextFrame(on: conn)
                case .failed, .cancelled:
                    if self.connection === conn {
                        self.handleDisconnected(reason: "Cast connection closed")
                    }
                default:
                    break
                }
            }
        }

        connectedDeviceName = device.name
        conn.start(queue: networkQueue)
    }

    func disconnect() {
        throttleTask?.cancel()
        throttleTask = nil
        heartbeatTask?.cancel()
        heartbeatTask = nil

        if let transportId {
            sendClose(to: transportId)
        }
        connection?.cancel()
        connection = nil
        transportId = nil

        let wasConnected = isConnected
        isConnected = false
        connectedDeviceName = nil
        if wasConnected {
            onConnectionChanged?(false)
        }
    }

    func sendCastState(isPlaying: Bool, volume: Float, bandGains: [Float], remainingSeconds: Int) {
        let payload = CastStatePayload(
            isPlaying: isPlaying,
            volume: volume,
            bandGains: bandGains,
            remainingSeconds: remainingSeconds
        )
        pendingState = payload
        guard isConnected, transportId != nil else { return }

        let now = Date()
        if now.timeIntervalSince(lastStateSendTime) >= 0.035 {
            flushPendingState()
        } else if throttleTask == nil {
            throttleTask = Task { @MainActor [weak self] in
                try? await Task.sleep(nanoseconds: 40_000_000)
                guard let self, !Task.isCancelled else { return }
                self.throttleTask = nil
                self.flushPendingState()
            }
        }
    }

    private func flushPendingState() {
        guard isConnected, let transportId, let payload = pendingState else { return }
        guard let jsonData = try? JSONEncoder().encode(payload),
              let jsonStr = String(data: jsonData, encoding: .utf8) else { return }
        lastStateSendTime = Date()
        sendWireMessage(
            CastWireMessage(
                sourceId: Self.senderId,
                destinationId: transportId,
                namespace: Self.customNamespace,
                payloadUTF8: jsonStr
            )
        )
    }

    private func sendConnect(to destination: String) {
        sendWireMessage(
            CastWireMessage(
                sourceId: Self.senderId,
                destinationId: destination,
                namespace: Self.connectionNS,
                payloadUTF8: "{\"type\":\"CONNECT\"}"
            )
        )
    }

    private func sendClose(to destination: String) {
        sendWireMessage(
            CastWireMessage(
                sourceId: Self.senderId,
                destinationId: destination,
                namespace: Self.connectionNS,
                payloadUTF8: "{\"type\":\"CLOSE\"}"
            )
        )
    }

    private func sendLaunch(appID: String) {
        let reqId = nextRequestId()
        sendWireMessage(
            CastWireMessage(
                sourceId: Self.senderId,
                destinationId: Self.receiverId,
                namespace: Self.receiverNS,
                payloadUTF8: "{\"type\":\"LAUNCH\",\"appId\":\"\(appID)\",\"requestId\":\(reqId)}"
            )
        )
    }

    private func nextRequestId() -> Int {
        defer { requestId += 1 }
        return requestId
    }

    private func sendWireMessage(_ message: CastWireMessage) {
        guard let conn = connection else { return }
        let data = message.encodeFramed()
        conn.send(content: data, completion: .contentProcessed { _ in })
    }

    private func startHeartbeat() {
        heartbeatTask?.cancel()
        heartbeatTask = Task { @MainActor [weak self] in
            while !Task.isCancelled {
                try? await Task.sleep(nanoseconds: 5_000_000_000)
                guard let self, !Task.isCancelled, self.connection != nil else { return }
                self.sendWireMessage(
                    CastWireMessage(
                        sourceId: Self.senderId,
                        destinationId: Self.receiverId,
                        namespace: Self.heartbeatNS,
                        payloadUTF8: "{\"type\":\"PING\"}"
                    )
                )
            }
        }
    }

    private func receiveNextFrame(on conn: NWConnection) {
        conn.receive(minimumIncompleteLength: 4, maximumLength: 4) { [weak self] headerData, _, isComplete, error in
            guard let self, error == nil, let headerData, headerData.count == 4 else {
                Task { @MainActor [weak self] in
                    if self?.connection === conn {
                        self?.handleDisconnected(reason: "Cast device disconnected")
                    }
                }
                return
            }

            let length = headerData.withUnsafeBytes { ptr -> Int in
                Int(UInt32(bigEndian: ptr.load(as: UInt32.self)))
            }
            guard length > 0, length < 262_144 else {
                if !isComplete {
                    Task { @MainActor [weak self] in self?.receiveNextFrame(on: conn) }
                }
                return
            }

            conn.receive(minimumIncompleteLength: length, maximumLength: length) { [weak self] bodyData, _, _, bodyError in
                guard let self, bodyError == nil, let bodyData else { return }
                if let msg = CastWireMessage.decode(from: bodyData) {
                    Task { @MainActor [weak self] in
                        self?.handleIncomingMessage(msg)
                    }
                }
                Task { @MainActor [weak self] in
                    if self?.connection === conn {
                        self?.receiveNextFrame(on: conn)
                    }
                }
            }
        }
    }

    private func handleIncomingMessage(_ msg: CastWireMessage) {
        if msg.namespace == Self.heartbeatNS, msg.payloadUTF8.contains("\"PING\"") {
            sendWireMessage(
                CastWireMessage(
                    sourceId: Self.senderId,
                    destinationId: msg.sourceId,
                    namespace: Self.heartbeatNS,
                    payloadUTF8: "{\"type\":\"PONG\"}"
                )
            )
            return
        }

        if msg.namespace == Self.receiverNS,
           let data = msg.payloadUTF8.data(using: .utf8),
           let json = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
           let type = json["type"] as? String {
            if type == "LAUNCH_ERROR" {
                handleDisconnected(reason: "Cast launch failed — verify BrownBlasterCastAppID")
                return
            }
            if type == "RECEIVER_STATUS",
               let status = json["status"] as? [String: Any],
               let applications = status["applications"] as? [[String: Any]] {
                let targetApp = applications.first { ($0["appId"] as? String) == castAppID }
                if let newTransportId = targetApp?["transportId"] as? String, newTransportId != transportId {
                    transportId = newTransportId
                    sendConnect(to: newTransportId)
                    isConnected = true
                    statusMessage = "Connected to \(connectedDeviceName ?? "Google Cast")"
                    onConnectionChanged?(true)
                    flushPendingState()
                }
            }
        }
    }

    private func handleDisconnected(reason: String) {
        heartbeatTask?.cancel()
        heartbeatTask = nil
        throttleTask?.cancel()
        throttleTask = nil
        connection?.cancel()
        connection = nil
        transportId = nil

        let wasConnected = isConnected
        isConnected = false
        connectedDeviceName = nil
        statusMessage = reason
        if wasConnected {
            onConnectionChanged?(false)
        }
    }
}
