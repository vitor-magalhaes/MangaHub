import { createContext } from 'react';

// local: a app está aberta no próprio computador, e não no telemóvel
export const AccessContext = createContext({ local: false });
