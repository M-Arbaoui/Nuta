import { useEffect, useLayoutEffect, useRef } from 'react';
import { useLocation, useNavigationType } from 'react-router';

/** Longest a back navigation waits for the page to grow tall enough to scroll back to where it was. */
const RESTORE_MS = 3000;

/**
 * Scroll restoration for the app's own scroller (#scrollable-page, not the
 * window, so the router's ScrollRestoration can't see it).
 *
 * - Every history entry remembers how far the page was scrolled when it was left.
 * - Back and forward (POP) return to that spot. The page's content often
 *   arrives after the route renders (lazy chunk, queries), so the restore keeps
 *   trying until the page is tall enough, and gives up when the user scrolls.
 * - A new page (PUSH or REPLACE) opens at the top.
 */
export function useScrollRestoration(): void {
  const location = useLocation();
  const type = useNavigationType();
  const positions = useRef(new Map<string, number>());
  const lastTop = useRef(0);
  const currentKey = useRef(location.key);
  const restoring = useRef(false);
  const cancel = useRef<(() => void) | null>(null);

  // Track the scroll position, except while a restore is moving it.
  useEffect(() => {
    const el = document.getElementById('scrollable-page');
    if (!el) return;
    const onScroll = () => {
      if (!restoring.current) lastTop.current = el.scrollTop;
    };
    el.addEventListener('scroll', onScroll, { passive: true });
    return () => el.removeEventListener('scroll', onScroll);
  }, []);

  useLayoutEffect(() => {
    if (location.key === currentKey.current) return;
    const el = document.getElementById('scrollable-page');
    cancel.current?.();

    // Remember where the page we are leaving had got to (the last scroll event,
    // which fires before this page's shorter content can clamp the offset).
    positions.current.set(currentKey.current, lastTop.current);
    currentKey.current = location.key;
    if (!el) return;

    const target = type === 'POP' ? (positions.current.get(location.key) ?? 0) : 0;
    if (target <= 0) {
      el.scrollTop = 0;
      lastTop.current = 0;
      return;
    }

    restoring.current = true;
    const started = performance.now();
    let frame = 0;
    const stop = () => {
      cancelAnimationFrame(frame);
      el.removeEventListener('wheel', stop);
      el.removeEventListener('touchstart', stop);
      el.removeEventListener('keydown', stop);
      el.removeEventListener('pointerdown', stop);
      restoring.current = false;
      lastTop.current = el.scrollTop;
      cancel.current = null;
    };
    cancel.current = stop;
    for (const event of ['wheel', 'touchstart', 'keydown', 'pointerdown'] as const) {
      el.addEventListener(event, stop, { passive: true });
    }
    const step = () => {
      el.scrollTop = target;
      const reached = Math.abs(el.scrollTop - target) <= 2;
      if (reached || performance.now() - started > RESTORE_MS) stop();
      else frame = requestAnimationFrame(step);
    };
    step();
  }, [location.key, type]);

  useEffect(() => () => cancel.current?.(), []);
}
