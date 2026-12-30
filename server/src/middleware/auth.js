import jwt from 'jsonwebtoken';
import { config } from '../config.js';
import { findDeviceByToken } from '../security.js';

export function signAdminToken() {
  return jwt.sign({ role: 'admin' }, config.jwtSecret, { expiresIn: '12h' });
}

export function requireAdmin(req, res, next) {
  const header = req.header('authorization') || '';
  if (!header.startsWith('Bearer ')) {
    return res.status(401).json({ error: 'Token de administrador requerido' });
  }
  try {
    const payload = jwt.verify(header.slice(7), config.jwtSecret);
    if (payload.role !== 'admin') {
      return res.status(403).json({ error: 'Se requiere rol de administrador' });
    }
    req.admin = payload;
    return next();
  } catch {
    return res.status(401).json({ error: 'Token inválido o expirado' });
  }
}

export async function requireDevice(req, res, next) {
  const header = req.header('authorization') || '';
  if (!header.startsWith('Bearer ')) {
    return res.status(401).json({ error: 'Dispositivo no vinculado' });
  }
  const token = header.slice(7).trim();
  if (!token) {
    return res.status(401).json({ error: 'Token de dispositivo inválido' });
  }
  try {
    const device = await findDeviceByToken(token);
    if (!device) {
      return res.status(401).json({ error: 'Token de dispositivo inválido' });
    }
    req.device = device;
    return next();
  } catch (error) {
    return next(error);
  }
}
