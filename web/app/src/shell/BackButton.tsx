import { ChevronLeft } from 'lucide-react';
import { useLocation, useNavigate } from 'react-router';

/**
 * Back arrow for every page except Home: one step back in history (the
 * scroll position comes back with it, see useScrollRestoration). A page opened
 * directly, with nothing behind it in this tab, goes to Home instead.
 */
export function BackButton({ size = 36 }: { size?: number }) {
  const navigate = useNavigate();
  const { pathname } = useLocation();
  if (pathname === '/' || pathname.startsWith('/home')) return null;
  const hasHistory = ((window.history.state as { idx?: number } | null)?.idx ?? 0) > 0;
  return (
    <button
      className="grid place-items-center rounded-full text-primary hover:bg-quinary"
      style={{ width: size, height: size }}
      aria-label="Back"
      onClick={() => (hasHistory ? void navigate(-1) : void navigate('/home'))}
    >
      <ChevronLeft size={size >= 40 ? 24 : 22} strokeWidth={2.2} />
    </button>
  );
}
