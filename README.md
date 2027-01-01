<div align="center">

<img src="frontend/electron/icon.png" width="96" alt="Logótipo do MangaHub" />

# MangaHub

**A tua biblioteca de manga, com um leitor a sério, numa app para o computador.**

[![CI](https://github.com/vitor-magalhaes/MangaHub/actions/workflows/ci.yml/badge.svg)](https://github.com/vitor-magalhaes/MangaHub/actions/workflows/ci.yml)
![Java 21](https://img.shields.io/badge/Java-21-e76f00)
![Spring Boot 4](https://img.shields.io/badge/Spring_Boot-4-6db33f)
![React 19](https://img.shields.io/badge/React-19-61dafb)
![Electron](https://img.shields.io/badge/Electron-45-47848f)

<img src="docs/biblioteca.png" alt="Biblioteca do MangaHub" />

</div>

O MangaHub junta a biblioteca, a pesquisa, as atualizações e a leitura numa só app. Usa o [Suwayomi](https://github.com/Suwayomi/Suwayomi-Server) como motor das extensões, mas trata de tudo sozinho: liga-o ao abrir, fecha-o ao sair e nunca te obriga a mexer nele para ler.

## O que faz

- **Biblioteca** com capas, filtro por título e número de capítulos por ler.
- **Pesquisa em todas as extensões ao mesmo tempo.** Cada uma aparece assim que responde, e a falha de uma não afeta as outras.
- **Atualizações** numa página própria, com os capítulos novos organizados por dia.
- **Leitor vertical** que guarda a página onde ficaste e marca os capítulos como lidos.
- **Score de 1 a 10** para cada manga.
- **Histórico** de leitura, agrupado por dia e por manga.
- **Estatísticas** com calendário de atividade, hábitos, géneros, scores, tempo de leitura, mangas esquecidos e o resumo de cada ano.
- **No telemóvel, em casa:** lê um código QR, escreve a palavra-passe e continua a leitura onde ficaste no computador.

| Página do manga | Leitor |
|---|---|
| ![Página de um manga](docs/manga.png) | ![Leitor de capítulos](docs/leitor.png) |

| Atualizações |
|---|
| ![Página de atualizações](docs/atualizacoes.png) |

| Estatísticas |
|---|
| ![Página de estatísticas](docs/estatisticas.png) |

| No telemóvel |
|---|
| ![MangaHub no telemóvel](docs/telemovel.png) |

<sub>Os mangas e os números das imagens são inventados para esta demonstração.</sub>

## Como funciona

```mermaid
flowchart LR
    E["Electron<br/>janela da app"] --> R["React<br/>interface"]
    T["Telemóvel<br/>na rede de casa"] -->|"palavra-passe"| B
    R -->|"/api"| B["Spring Boot<br/>backend"]
    B -->|GraphQL| S["Suwayomi<br/>extensões"]
    S --> F["Fontes de manga"]
    E -.->|"liga e desliga"| B
    B -.->|"liga e desliga"| S
```

Algumas decisões do projeto:

- **O Suwayomi é só uma ponte.** A interface nunca fala com ele, nem para ir buscar capas ou páginas. O backend converte tudo para um formato próprio, por isso o motor pode mudar sem tocar na interface.
- **Nenhum processo fica esquecido.** Cada processo vigia quem o abriu e termina de forma limpa quando esse fecha, mesmo depois de uma falha. Assim a base de dados da biblioteca não é interrompida a meio.
- **As estatísticas não enganam.** Os capítulos marcados como lidos em bloco contam para os totais, mas não para a atividade nem para os hábitos.
- **O acesso pela rede é fechado por omissão.** Só funciona depois de escolheres uma palavra-passe no computador, e só para aparelhos da rede de casa.
- **Um Suwayomi já aberto é respeitado.** O MangaHub usa-o, mas não o fecha.

## Instalação

Precisas de Windows, [Java 21](https://adoptium.net), [Node.js](https://nodejs.org) 22 ou mais recente, e do [Suwayomi-Server](https://github.com/Suwayomi/Suwayomi-Server/releases) instalado em `C:\Program Files\Suwayomi-Server`, com as tuas extensões.

```bash
git clone https://github.com/vitor-magalhaes/MangaHub.git
cd MangaHub/frontend
npm install
```

Depois, faz duplo clique em `MangaHub.cmd`. Na primeira vez demora mais, porque compila o backend.

Para mudar a pasta do Suwayomi ou as extensões que aparecem na pesquisa, edita [`application.properties`](mangahub-backend/src/main/resources/application.properties).

## Desenvolvimento

| Comando | Pasta | Para que serve |
|---|---|---|
| `npm start` | `frontend` | Compila e abre a app completa |
| `npm run dev` | `frontend` | Interface com recarregamento automático (requer o backend aberto) |
| `npm run electron:dev` | `frontend` | Janela da app ligada ao servidor de desenvolvimento |
| `npm run lint` | `frontend` | Verifica o código da interface |
| `.\mvnw spring-boot:run` | `mangahub-backend` | Só o backend, na porta 8081 |
| `.\mvnw test` | `mangahub-backend` | Testes do backend, com um Suwayomi simulado |

## Próximos passos

- [ ] Capítulos guardados no telemóvel para ler com o computador desligado

## Aviso

O MangaHub não aloja nem distribui conteúdos e não tem ligação ao Suwayomi nem às fontes. O que aparece na app depende das extensões que cada pessoa instala. Apoia os autores sempre que puderes.
