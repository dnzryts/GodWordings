import type { ReactNode } from 'react';

/** A little sky that follows the clock, like the phone app's Today page. */
export function Sky({ children }: { children: ReactNode }) {
  const h = new Date().getHours();
  const kind = h >= 7 && h < 17 ? 'day' : h >= 20 || h < 5 ? 'night' : '';
  return (
    <div className={`sky ${kind}`}>
      {kind === 'night' && <div className="stars" />}
      <div className="cloud" style={{ top: 30 }} />
      <div className="cloud" style={{ top: 90, animationDelay: '-25s', width: 120 }} />
      {children}
    </div>
  );
}

export const greeting = () => {
  const h = new Date().getHours();
  return h < 12 ? 'Good morning' : h < 17 ? 'Good afternoon' : 'Good evening';
};
