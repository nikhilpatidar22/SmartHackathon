import { z } from 'zod';

/**
 * Zod request schemas. `.strict()` rejects unknown fields, so a client cannot
 * sneak in `"role": "ADMIN"` during signup: the request fails validation
 * instead of silently ignoring it.
 */

export const signupSchema = z
  .object({
    name: z
      .string({ required_error: 'Name is required' })
      .trim()
      .min(2, 'Name must be at least 2 characters')
      .max(120, 'Name must be at most 120 characters'),
    email: z
      .string({ required_error: 'Email is required' })
      .trim()
      .toLowerCase()
      .email('A valid email address is required')
      .max(320, 'Email must be at most 320 characters'),
    password: z
      .string({ required_error: 'Password is required' })
      .min(8, 'Password must be at least 8 characters')
      .max(72, 'Password must be at most 72 characters')
      .regex(/[A-Za-z]/, 'Password must contain at least one letter')
      .regex(/[0-9]/, 'Password must contain at least one number'),
  })
  .strict();

export const loginSchema = z
  .object({
    email: z
      .string({ required_error: 'Email is required' })
      .trim()
      .toLowerCase()
      .email('A valid email address is required')
      .max(320),
    // Do not apply strength rules on login: just accept what the user typed.
    password: z
      .string({ required_error: 'Password is required' })
      .min(1, 'Password is required')
      .max(72),
  })
  .strict();

export const refreshSchema = z
  .object({
    refreshToken: z
      .string({ required_error: 'refreshToken is required' })
      .min(20, 'refreshToken is invalid')
      .max(512, 'refreshToken is invalid'),
  })
  .strict();

export const logoutSchema = z
  .object({
    refreshToken: z
      .string()
      .min(20, 'refreshToken is invalid')
      .max(512, 'refreshToken is invalid')
      .optional(),
  })
  .strict()
  .default({});
