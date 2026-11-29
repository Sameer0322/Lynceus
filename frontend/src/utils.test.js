import { describe, it, expect, vi } from 'vitest';
import { stCls, stLabel, stIconText, ago, dur, sha7, shortRepo, jwtDecode } from './utils';

describe('stCls', () => {
  it('returns running for in_progress', () => {
    expect(stCls('in_progress', null)).toBe('running');
  });
  it('returns running for queued', () => {
    expect(stCls('queued', null)).toBe('running');
  });
  it('returns waiting for waiting', () => {
    expect(stCls('waiting', null)).toBe('waiting');
  });
  it('returns success for completed + success', () => {
    expect(stCls('completed', 'success')).toBe('success');
  });
  it('returns failure for completed + failure', () => {
    expect(stCls('completed', 'failure')).toBe('failure');
  });
  it('returns failure for completed + timed_out', () => {
    expect(stCls('completed', 'timed_out')).toBe('failure');
  });
  it('returns pending as default', () => {
    expect(stCls('completed', 'skipped')).toBe('pending');
  });
});

describe('stLabel', () => {
  it('returns Running for in_progress', () => {
    expect(stLabel('in_progress', null)).toBe('Running');
  });
  it('returns Queued for queued', () => {
    expect(stLabel('queued', null)).toBe('Queued');
  });
  it('returns Waiting for waiting', () => {
    expect(stLabel('waiting', null)).toBe('Waiting');
  });
  it('returns Success for completed + success', () => {
    expect(stLabel('completed', 'success')).toBe('Success');
  });
  it('returns Failed for completed + failure', () => {
    expect(stLabel('completed', 'failure')).toBe('Failed');
  });
  it('returns Cancelled for completed + cancelled', () => {
    expect(stLabel('completed', 'cancelled')).toBe('Cancelled');
  });
  it('returns Timed out for completed + timed_out', () => {
    expect(stLabel('completed', 'timed_out')).toBe('Timed out');
  });
  it('falls back to conclusion string for unknown conclusion', () => {
    expect(stLabel('completed', 'unknown_val')).toBe('unknown_val');
  });
  it('returns Unknown for missing status', () => {
    expect(stLabel(null, null)).toBe('Unknown');
  });
});

describe('stIconText', () => {
  it('returns null for in_progress', () => {
    expect(stIconText('in_progress', null)).toBeNull();
  });
  it('returns null for queued', () => {
    expect(stIconText('queued', null)).toBeNull();
  });
  it('returns pause for waiting', () => {
    expect(stIconText('waiting', null)).toBe('⏸');
  });
  it('returns check for success', () => {
    expect(stIconText('completed', 'success')).toBe('✓');
  });
  it('returns cross for failure', () => {
    expect(stIconText('completed', 'failure')).toBe('✗');
  });
  it('returns dot for unknown conclusion', () => {
    expect(stIconText('completed', 'unknown')).toBe('·');
  });
});

describe('ago', () => {
  it('returns empty string for falsy input', () => {
    expect(ago(null)).toBe('');
    expect(ago('')).toBe('');
  });
  it('returns seconds ago', () => {
    const d = new Date(Date.now() - 30 * 1000).toISOString();
    expect(ago(d)).toBe('30s ago');
  });
  it('returns minutes ago', () => {
    const d = new Date(Date.now() - 5 * 60 * 1000).toISOString();
    expect(ago(d)).toBe('5m ago');
  });
  it('returns hours ago', () => {
    const d = new Date(Date.now() - 3 * 3600 * 1000).toISOString();
    expect(ago(d)).toBe('3h ago');
  });
  it('returns days ago', () => {
    const d = new Date(Date.now() - 2 * 86400 * 1000).toISOString();
    expect(ago(d)).toBe('2d ago');
  });
});

describe('dur', () => {
  it('returns empty string for missing start', () => {
    expect(dur(null, null)).toBe('');
  });
  it('returns seconds for short duration', () => {
    const a = new Date(Date.now() - 45 * 1000).toISOString();
    expect(dur(a)).toBe('45s');
  });
  it('returns minutes and seconds for longer duration', () => {
    const a = new Date(Date.now() - 125 * 1000).toISOString();
    expect(dur(a)).toBe('2m 5s');
  });
  it('accepts explicit end time', () => {
    const a = new Date(1000).toISOString();
    const b = new Date(61000).toISOString();
    expect(dur(a, b)).toBe('1m 0s');
  });
});

describe('sha7', () => {
  it('returns first 7 characters', () => {
    expect(sha7('abc1234def567')).toBe('abc1234');
  });
  it('returns empty string for falsy input', () => {
    expect(sha7(null)).toBe('');
    expect(sha7('')).toBe('');
  });
});

describe('shortRepo', () => {
  it('returns repo name without owner', () => {
    expect(shortRepo('my-org/my-repo')).toBe('my-repo');
  });
  it('returns input as-is when no slash', () => {
    expect(shortRepo('standalone')).toBe('standalone');
  });
});

describe('jwtDecode', () => {
  it('decodes a valid JWT payload', () => {
    const payload = { sub: 'alice', role: 'admin', exp: 9999999999 };
    const encoded = btoa(JSON.stringify(payload))
      .replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
    const token = `header.${encoded}.sig`;
    expect(jwtDecode(token)).toEqual({ username: 'alice', role: 'admin', exp: 9999999999 });
  });
  it('returns null for a malformed token', () => {
    expect(jwtDecode('not.a.token')).toBeNull();
  });
  it('returns null for falsy input', () => {
    expect(jwtDecode(null)).toBeNull();
  });
});
