import * as authService from '../services/authService.js';
import { sendSuccess } from '../utils/response.js';

function requestMeta(req) {
  return {
    userAgent: req.get('user-agent'),
    ipAddress: req.ip,
  };
}

export async function signup(req, res) {
  const result = await authService.signup({ ...req.body, ...requestMeta(req) });
  return sendSuccess(res, {
    statusCode: 201,
    message: 'Account created successfully',
    data: result,
  });
}

export async function login(req, res) {
  const result = await authService.login({ ...req.body, ...requestMeta(req) });
  return sendSuccess(res, {
    statusCode: 200,
    message: 'Login successful',
    data: result,
  });
}

export async function refresh(req, res) {
  const result = await authService.refresh({ ...req.body, ...requestMeta(req) });
  return sendSuccess(res, {
    statusCode: 200,
    message: 'Token refreshed successfully',
    data: result,
  });
}

export async function logout(req, res) {
  await authService.logout({
    userId: req.auth.userId,
    jti: req.auth.jti,
    expiresAt: req.auth.expiresAt,
    refreshToken: req.body.refreshToken,
  });
  return sendSuccess(res, {
    statusCode: 200,
    message: 'Logged out successfully',
    data: null,
  });
}

export async function me(req, res) {
  const user = await authService.getCurrentUser(req.auth.userId);
  return sendSuccess(res, {
    statusCode: 200,
    message: 'Current user fetched successfully',
    data: { user },
  });
}
