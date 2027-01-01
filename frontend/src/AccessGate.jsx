import { useEffect, useState } from 'react';
import { getAccess, login } from './api';
import { AccessContext } from './access';

// No telemóvel, pede a palavra-passe antes de mostrar a app
function AccessGate({ children }) {
  const [access, setAccess] = useState(null);
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    let active = true;

    getAccess().then(
      (result) => active && setAccess(result),
      (err) => active && setError(err.message)
    );

    return () => {
      active = false;
    };
  }, [attempt]);

  async function handleLogin(event) {
    event.preventDefault();
    setError('');

    try {
      await login(password);
      setAttempt(attempt + 1);
    } catch (err) {
      setError(err.message);
    }
  }

  if (access?.allowed) {
    return (
      <AccessContext value={{ local: access.local }}>
        {children}
      </AccessContext>
    );
  }

  return (
    <div className="app">
      <div className="splash">
        <img src="/favicon.svg" alt="" />

        {access && !access.enabled && (
          <p>
            O acesso pelo telemóvel está desligado. Ativa-o no computador, na
            página Telemóvel do MangaHub.
          </p>
        )}

        {access?.enabled && (
          <form className="login-form" onSubmit={handleLogin}>
            <label htmlFor="password">Palavra-passe do MangaHub</label>
            <input
              id="password"
              type="password"
              className="field"
              autoComplete="current-password"
              required
              minLength={6}
              value={password}
              onChange={(event) => setPassword(event.target.value)}
            />
            <button type="submit" className="primary-button">
              Entrar
            </button>
          </form>
        )}

        {error && <p className="error-message">{error}</p>}
        {error && !access && (
          <button
            type="button"
            className="primary-button"
            onClick={() => {
              setError('');
              setAttempt(attempt + 1);
            }}
          >
            Tentar outra vez
          </button>
        )}
      </div>
    </div>
  );
}

export default AccessGate;
