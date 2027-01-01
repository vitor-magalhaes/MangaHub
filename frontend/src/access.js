import { createContext } from 'react';

// local: a app está aberta no próprio computador, e não no telemóvel
// app: estado da app Android; não existe no navegador
export const AccessContext = createContext({ local: false });
