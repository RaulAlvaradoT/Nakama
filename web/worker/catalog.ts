import type { Env } from "./types";

type CfRequestInit = RequestInit & {
  cf: {
    cacheTtl: number;
    cacheEverything: boolean;
  };
};

export async function fetchPublicCatalog(
  env: Pick<Env, "R2_PUBLIC_BASE">,
): Promise<Response> {
  const base = env.R2_PUBLIC_BASE.replace(/\/+$/, "");
  const init: CfRequestInit = {
    method: "GET",
    cf: { cacheTtl: 60, cacheEverything: true },
  };
  return fetch(`${base}/public-catalog.json`, init);
}
