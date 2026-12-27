import { z } from 'zod';

/** Aliases the backend reserves (UrlValidator.RESERVED_ALIASES): paths of the API, the server or this app. */
const restrictedAliases = [
  'api',
  'auth',
  'actuator',
  'swagger-ui',
  'swagger',
  'metrics',
  'health',
  'admin',
  'v3',
  'error',
  'assets',
  'dashboard',
  'links',
  'learn',
  'study',
];

export const normalizeUrl = (url: string) => {
  let trimmed = (url || '').trim();
  if (!trimmed) return trimmed;
  if (!/^https?:\/\//i.test(trimmed)) {
    trimmed = `https://${trimmed}`;
  }
  return trimmed;
};

/** Custom alias rule, the same as the backend's UrlValidator: 4-30 of [0-9a-zA-Z_-], not reserved. */
export const aliasSchema = z
  .string()
  .regex(/^[0-9a-zA-Z_-]{4,30}$/, 'Alias must be 4-30 characters (alphanumeric, dash, underscore)')
  .refine((alias) => !restrictedAliases.includes(alias.toLowerCase()), 'This alias is reserved');
