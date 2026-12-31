export interface Fetcher {
  fetch(request: Request): Promise<Response>;
}

export interface RateLimit {
  limit(options: { key: string }): Promise<{ success: boolean }>;
}

export interface Env {
  ASSETS: Fetcher;
  ACCESS_PIN_HASH: string;
  SESSION_SECRET: string;
  R2_PUBLIC_BASE: string;
  LOGIN_RATE_LIMITER: RateLimit;
}
