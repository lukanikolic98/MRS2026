import { formatDuration } from './duration';

describe('formatDuration', () => {
  it('should write minutes, hours, or both', () => {
    expect(formatDuration(1800)).toBe('30 min');
    expect(formatDuration(3600)).toBe('1 h');
    expect(formatDuration(5400)).toBe('1 h 30 min');
    expect(formatDuration(60)).toBe('1 min');
  });
});
