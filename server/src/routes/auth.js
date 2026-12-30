import { Router } from 'express';
import { z } from 'zod';
import { asyncHandler } from '../utils/async-handler.js';
import {
  createDevice,
  generateDeviceToken,
  hashDeviceToken,
  verifyAdminPin,
} from '../security.js';

export const authRouter = Router();

const pairSchema = z.object({
  code: z.string().regex(/^\d{4,8}$/, 'Código inválido'),
  label: z.string().trim().min(1).max(80).optional(),
});

authRouter.post(
  '/auth/pair',
  asyncHandler(async (req, res) => {
    const parsed = pairSchema.safeParse(req.body ?? {});
    if (!parsed.success) {
      return res.status(400).json({ error: 'Código inválido (4 a 8 dígitos)' });
    }

    const verification = await verifyAdminPin(parsed.data.code);
    if (!verification.ok) {
      return res.status(verification.status).json({ error: verification.error });
    }

    const token = generateDeviceToken();
    const device = await createDevice(hashDeviceToken(token), parsed.data.label || 'Android');
    res.setHeader('Cache-Control', 'no-store');
    return res.json({ token, deviceId: device.id });
  }),
);
