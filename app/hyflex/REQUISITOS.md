# Requisitos do `:hyflex`

O Hyflex é um navegador normal e enxuto, com bom controle de mídia e com o estado exposto para
fora, como o Chrome do desktop expõe a mídia ao controle do Windows. Quem usa (o app) decide;
o Hyflex informa e executa.

Fora do Hyflex: manter a mídia tocando, retomar depois de uma queda e tudo que é por site
(desktop, bloqueio, tela cheia automática, plugins). Isso é da camada de cima.

## G1 — Não trava

- **NAV-1** Toda navegação termina, falha ou é cancelada. Sem resposta do servidor, falha como
  `timeout` dentro de um prazo.
- **NAV-2** O estado de carregamento nunca fica ligado depois que a navegação terminou, falhou ou
  foi parada.
- **NAV-3** `reload()` durante um carregamento recarrega a navegação em curso, não a anterior.
- **NAV-4** `stopLoading()` e abrir outro endereço encerram uma página que não responde.
- **VIEW-1** A `WebView` vive sem tela (janela de fundo) sem pausar a página.
- **VIEW-2** Se o renderer morrer, o Hyflex recria a `WebView` e avisa. Não retoma nada sozinho.
- **PERF-1** Comandos (navegação e mídia) têm efeito visível em até 100 ms no celular do carro.
- **PERF-2** O que o Hyflex põe por cima não deixa a carga de página mais lenta que uma `WebView`
  pura abrindo a mesma página.

## G2 — Mídia da página

- **MED-1** O Hyflex instala `navigator.mediaSession` e `MediaMetadata` quando o WebView não os
  tem, no início do documento, antes de qualquer script da página. Medida: os testes
  `wpt.live/mediasession` dão o mesmo placar do Chrome no mesmo aparelho (116/125).
- **MED-2** O Hyflex elege a mídia ativa da página: o maior elemento audível tocando, senão o mais
  pronto.
- **MED-3** Comandos: tocar, pausar, parar, ir para uma posição, avançar/recuar N segundos,
  próxima e anterior.
- **MED-4** Cada comando vai primeiro ao handler que a página registrou na media session; sem
  handler, ao elemento eleito. Próxima e anterior só existem com handler.
- **MED-5** Metadados: os da media session; sem eles, o título da página, o host e o ícone.
- **MED-6** A descoberta da mídia é automática em todo documento, sem chamada do app.
- **MED-7** Um documento novo zera a mídia do anterior.

## G3 — Estado exposto para fora

Cada estado é publicado no `MediaListener` só quando muda, pronto para gatilho, sem que o app
precise juntar eventos.

- **STA-1** Navegação: começou, comitou, terminou, falhou (com o tipo, inclusive status HTTP),
  cancelada.
- **STA-2** URL mudou, com o tipo: `NEW_DOCUMENT`, `SAME_DOCUMENT`, `HISTORY`, `RELOAD`.
- **STA-3** Estágio do documento, sempre na ordem `COMMITTED → DOM_READY → LOADED → IDLE`, mais
  `ROUTE_CHANGED`.
- **STA-4** Carregando: sim ou não.
- **STA-5** Mídia, num objeto só:
  - presença: nenhuma, vídeo, áudio;
  - reprodução: ociosa, carregando, tocando, em buffer, pausada, terminou;
  - posição e duração (duração nula para ao vivo);
  - metadados (título, artista, álbum, capa);
  - ações disponíveis;
  - documento a que pertence.
- **STA-6** Tela cheia: entrou, saiu.
- **STA-7** Renderização: com tela ou em segundo plano.

Gatilhos que saem do STA-5 sem lógica no app: "tem vídeo", "começou a tocar", "travou
carregando", "pausou", "terminou", "trocou de faixa".

## G4 — Navegador como o Chrome

- **BRW-1** Voltar e avançar se comportam como no Chrome, inclusive pulando a entrada que uma
  página empilhou sem gesto.
- **BRW-2** Voltar a partir da tela de erro vai à última página boa.
- **BRW-3** Status HTTP de erro do documento principal é falha, e a página que o servidor mandou
  fica.
- **BRW-4** A página de erro do próprio Chromium (`chrome-error://`) não recebe o bootstrap nem
  scripts de quem usa.
- **BRW-5** https primeiro, com uma queda para http lembrada por host.
- **BRW-6** Tela de erro própria, com a ação de tentar de novo.
- **BRW-7** O que é por site entra só por porta (`HyflexPolicy`): user agent, bloqueio, http
  lembrado, permissões.

## Verificação

- Regra pura: JUnit em `app/hyflex/src/test/`.
- Comportamento: `npm run hyflex` (`tests/hyflex/`) no `:hyflex-sample`, um teste por requisito.
- PERF-1 e PERF-2: medidos no celular do carro, contra a versão anterior.

## Limites conhecidos

- **MED-1:** o início do documento vem da mesma API do provedor do WebView que o
  `androidx.webkit` usa, chamada por reflexão (`DOCUMENT_START_SCRIPT:1`, WebView 87+, API 28+).
  Sem ela, o polyfill entra no `onPageStarted` e um script em linha que roda enquanto o HTML
  ainda é lido não o encontra.

## Depois

- Mecanismo para acoplar plugins direto no Hyflex.

## Estado em 2026-12-02

Suíte `tests/hyflex/`: 35 de 35 no emulador. JUnit de `:hyflex` e `:fiezta` verde.

| Requisito | Estado |
|---|---|
| NAV-1 | feito: sem resposta em 30 s, falha `timeout` |
| NAV-2, NAV-3, NAV-4 | feito |
| VIEW-1 | feito |
| VIEW-2 | falta: `markMediaInterrupted`/`resumeMediaIfInterrupted` ainda no Hyflex; tirar exige mexer no app |
| PERF-1, PERF-2 | não medido |
| MED-1 | feito |
| MED-2 a MED-7 | feito |
| STA-1 a STA-5, STA-7 | feito |
| STA-6 | verificar |
| BRW-1 a BRW-7 | feito |
