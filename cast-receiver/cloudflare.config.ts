export default {
  worker: {
    name: "brownblaster-cast-receiver",
    compatibilityDate: "2026-12-08",
    domains: ["cast.brownblaster.app"],
    workersDev: false,
    observability: {
      enabled: true,
      redactQueryString: true,
      traces: {
        enabled: true,
      },
    },
  },
};
