import { useEffect, useState } from 'react';

// Carrega dados ao abrir a página; "load" tem de ser uma função estável
export function useLoad(load, param) {
  const [state, setState] = useState({ loading: true });

  useEffect(() => {
    let active = true;

    load(param).then(
      (data) => active && setState({ data }),
      (err) => active && setState({ error: err.message })
    );

    return () => {
      active = false;
    };
  }, [load, param]);

  return state;
}
