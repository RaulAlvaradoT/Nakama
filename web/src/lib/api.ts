import { catalogSchema, type Catalog } from "../types/catalog";

export class UnauthorizedError extends Error {
  constructor() {
    super("Sesión no autorizada");
    this.name = "UnauthorizedError";
  }
}

export class CatalogError extends Error {
  constructor(message = "No se pudo cargar el catálogo") {
    super(message);
    this.name = "CatalogError";
  }
}

export async function fetchCatalog(): Promise<Catalog> {
  let response: Response;
  try {
    response = await fetch("/api/catalog", {
      credentials: "same-origin",
      cache: "no-store",
    });
  } catch {
    throw new CatalogError("No se pudo conectar con el catálogo");
  }

  if (response.status === 401) throw new UnauthorizedError();
  if (!response.ok) {
    throw new CatalogError(`Catálogo no disponible (${response.status})`);
  }

  let payload: unknown;
  try {
    payload = await response.json();
  } catch {
    throw new CatalogError("Respuesta de catálogo inválida");
  }

  const result = catalogSchema.safeParse(payload);
  if (!result.success) {
    throw new CatalogError("Catálogo con formato inválido");
  }
  return result.data;
}
