import { useEffect, useState } from 'react';
import { getSuwayomiStatus, startSuwayomi } from './api';

const POLL_INTERVAL = 1000;
// Logo ao abrir, o backend pode ainda não ter começado a ligar o Suwayomi
const OFFLINE_TOLERANCE = 5;

// Só mostra a app quando o Suwayomi está pronto a responder
function SuwayomiGate({ children }) {
  const [state, setState] = useState('STARTING');
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    let active = true;
    let timer;
    let failures = 0;

    async function check() {
      const status = await getSuwayomiStatus().catch(() => null);
      if (!active) return;

      if (status?.state === 'READY') {
        setState('READY');
        return;
      }

      failures = status?.state === 'STARTING' ? 0 : failures + 1;
      if (failures >= OFFLINE_TOLERANCE) {
        setState('OFFLINE');
        return;
      }

      timer = setTimeout(check, POLL_INTERVAL);
    }

    check();

    return () => {
      active = false;
      clearTimeout(timer);
    };
  }, [attempt]);

  async function retry() {
    setState('STARTING');
    await startSuwayomi().catch(() => {});
    setAttempt((current) => current + 1);
  }

  if (state === 'READY') return children;

  return (
    <div className="app">
      <div className="splash" role="status">
        <img src="/favicon.svg" alt="" />
        {state === 'STARTING' ? (
          <p>A preparar a tua biblioteca…</p>
        ) : (
          <>
            <p>
              Não foi possível ligar o Suwayomi. Confirma que está instalado
              e tenta outra vez.
            </p>
            <button
              type="button"
              className="primary-button"
              onClick={retry}
            >
              Tentar outra vez
            </button>
          </>
        )}
      </div>
    </div>
  );
}

export default SuwayomiGate;
