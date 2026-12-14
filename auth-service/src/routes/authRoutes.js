import { Router } from 'express';
import * as authController from '../controllers/authController.js';
import { authenticate } from '../middleware/authenticate.js';
import { authLimiter } from '../middleware/rateLimit.js';
import { validate } from '../middleware/validate.js';
import {
  loginSchema,
  logoutSchema,
  refreshSchema,
  signupSchema,
} from '../validators/authValidators.js';
import { asyncHandler } from '../utils/asyncHandler.js';

export const authRouter = Router();

authRouter.post('/signup', authLimiter, validate(signupSchema), asyncHandler(authController.signup));
authRouter.post('/login', authLimiter, validate(loginSchema), asyncHandler(authController.login));
authRouter.post('/refresh', authLimiter, validate(refreshSchema), asyncHandler(authController.refresh));
authRouter.post(
  '/logout',
  authenticate,
  validate(logoutSchema),
  asyncHandler(authController.logout),
);
authRouter.get('/me', authenticate, asyncHandler(authController.me));
