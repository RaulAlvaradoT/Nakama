import { Router } from 'express';
import { getCatalog, getCatalogVersion } from '../catalog.js';
import { asyncHandler } from '../utils/async-handler.js';

export const catalogRouter = Router();

catalogRouter.get(
  '/catalog/version',
  asyncHandler(async (_req, res) => {
    const meta = await getCatalogVersion();
    res.setHeader('Cache-Control', 'no-store');
    res.json(meta);
  })
);

catalogRouter.get(
  '/catalog',
  asyncHandler(async (_req, res) => {
    const catalog = await getCatalog();
    res.setHeader('Cache-Control', 'public, max-age=60, stale-while-revalidate=300');
    res.json(catalog);
  })
);
