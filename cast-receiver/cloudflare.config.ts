export default {
  worker: {
    name: "brownblaster-cast-receiver",
    compatibilityDate: "2026-12-08",
    domains: ["cast.brownblaster.app"],
    observability: {
      enabled: true,
      traces: {
        enabled: true,
      },
    },
  },
};
