import jwt from 'jsonwebtoken';
import { config } from '../config.js';

export function signAdminToken() {
  return jwt.sign({ role: 'admin' }, config.jwtSecret, { expiresIn: '12h' });
}

export function requireHouseholdKey(req, res, next) {
  if (!config.householdKey) return next();
  const provided = req.header('x-nakama-key') || '';
  if (provided !== config.householdKey) {
    return res.status(401).json({ error: 'Clave de hogar inválida' });
  }
  return next();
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
