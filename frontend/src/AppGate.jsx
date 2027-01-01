import { useCallback, useEffect, useState } from 'react';
import { getAppState } from './api';
import { AccessContext } from './access';
import ConnectForm from './ConnectForm';

const POLL_INTERVAL = 10_000;
const SYNC_POLL_INTERVAL = 2000;

// Na app Android, só é preciso ligar ao computador na primeira vez. Depois
// abre sempre, com ou sem ligação.
function AppGate({ children }) {
  const [state, setState] = useState(null);

  const refresh = useCallback(() => getAppState().then(setState), []);
  const syncing = state?.syncing;

  useEffect(() => {
    let active = true;
    let timer;

    async function poll() {
      if (document.visibilityState === 'visible') {
        const next = await getAppState().catch(() => null);
        if (!active) return;
        if (next) setState(next);
      }
      timer = setTimeout(poll, syncing ? SYNC_POLL_INTERVAL : POLL_INTERVAL);
    }

    function handleVisibility() {
      if (document.visibilityState !== 'visible') return;
      clearTimeout(timer);
      poll();
    }

    poll();
    document.addEventListener('visibilitychange', handleVisibility);

    return () => {
      active = false;
      clearTimeout(timer);
      document.removeEventListener('visibilitychange', handleVisibility);
    };
  }, [syncing]);

  if (state?.address) {
    return (
      <AccessContext value={{ local: false, app: state, refresh }}>
        {children}
      </AccessContext>
    );
  }

  return (
    <div className="app">
      <div className="splash">
        <img src="/favicon.svg" alt="" />
        {state && (
          <>
            <p>
              Liga a app ao MangaHub do computador. O endereço está lá, na
              página Telemóvel.
            </p>
            <ConnectForm
              initialAddress={state.suggestedAddress}
              onConnected={refresh}
            />
          </>
        )}
      </div>
    </div>
  );
}

export default AppGate;
