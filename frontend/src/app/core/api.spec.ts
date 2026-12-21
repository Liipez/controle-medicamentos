import { describe, expect, it } from 'vitest';
import { horaDe } from './api';

describe('horaDe', () => {
  it('pega a hora do jeito que a API mandou', () => {
    expect(horaDe('2026-12-21T18:00:00-03:00')).toBe('18:00');
  });

  it('não converte para o fuso do navegador', () => {
    expect(horaDe('2026-12-21T07:05:00-05:00')).toBe('07:05');
  });

  it('ignora segundos e frações', () => {
    expect(horaDe('2026-12-21T23:30:00.123-03:00')).toBe('23:30');
  });
});
