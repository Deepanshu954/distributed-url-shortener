import { z } from 'zod';

/** Aliases the backend reserves (they would shadow API or ops routes). */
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
