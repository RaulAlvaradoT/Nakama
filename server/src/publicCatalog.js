function withoutCoverFields(entity) {
  const { coverKey, coverUrl, coverLargeUrl, ...rest } = entity ?? {};
  void coverKey;
  void coverUrl;
  void coverLargeUrl;
  return rest;
}

/**
 * Devuelve una copia pública del catálogo sin las portadas personales de R2.
 * Android sigue usando catalog.json; la web consume public-catalog.json.
 */
export function toPublicCatalog(catalog) {
  const source = catalog ?? {};
  const sagas = Array.isArray(source.sagas) ? source.sagas : [];
  return {
    version: source.version,
    generatedAt: source.generatedAt,
    sagas: sagas.map((saga) => {
      const cleanSaga = withoutCoverFields(saga);
      const arcs = Array.isArray(saga.arcs) ? saga.arcs : [];
      return {
        ...cleanSaga,
        arcs: arcs.map((arc) => {
          const cleanArc = withoutCoverFields(arc);
          const episodes = Array.isArray(arc.episodes) ? arc.episodes : [];
          return { ...cleanArc, episodes };
        }),
      };
    }),
  };
}
