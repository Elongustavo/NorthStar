# Handoff — menu de cockpit no painel (branch `cockpit-menu`)

Contexto para continuar este trabalho no Claude Code, no PC do Elon.
Leia também o `CLAUDE.md` da raiz. Responda sempre em português, direto, sem rodeio.
O Elon não programa: explique passos de terminal um de cada vez e entregue arquivos completos.

## Direção do projeto (decidida pelo Elon)

- O foco mudou de **navegação** para **cockpit interativo** no painel Tripper que ele já tem.
  Nada de tela extra no guidão; nada de Android Auto (não roda no Tripper).
- Apps que ele usa: **Waze** (mapa), **Deezer** (música), **WhatsApp** (mensagens).
  Quer **acionar o Google Assistente** pelo menu e falar com ele pelo intercomunicador do capacete.
- Celular: **Samsung Galaxy S23 Ultra** (One UI). Moto: Himalayan 450 2026. Firmware do painel: desconhecido (o autor original usa 11.63).
- Ele achou a v1 "muito quadrada". A proposta seguinte é o visual **redondo** (ainda sem aprovação dele)
  (carrossel de círculos estilo relógio) — referência viva em `docs/design/cockpit-simulador.html`
  (abra no navegador; é a especificação visual e de comportamento, com as mesmas medidas do quadro 526×300).

## O que já está no branch `cockpit-menu`

- `dash/cockpit/CockpitMenu.kt` — estado + lógica do joystick (v1: Música / Mensagens / Mapa).
- `dash/cockpit/CockpitRenderer.kt` — desenho **v1 quadrado** (precisa ser trocado pelo redondo).
- `MapRenderer.kt` — chama `CockpitRenderer.draw` no fim do quadro.
- `DashViewModel.kt` — `onButton` passa primeiro pelo menu (exceto com chamada tocando);
  a assinatura do quadro inclui `CockpitMenu.signature()` (menu e faixa de notificação redesenham na hora).
- `MediaInfoProvider.kt` — `isPlaying()` e `playPause()`.
- `NotificationInfoProvider.kt` — histórico das últimas 10 notificações.
- `NorthstarNotificationListener.kt` (já no main) — WhatsApp, Telegram, SMS e Gmail viram faixa no painel.

## Códigos do joystick (UDP/2002, `09 00 0001 XX`)

| Botão | Modo mapa | Modo música do painel | Fonte |
|---|---|---|---|
| Direita | 0x13 | 0x09 | better-dash / Northstar |
| Esquerda | 0x14 | 0x0A | better-dash / Northstar |
| Baixo | 0x15 | 0x07 | better-dash / Northstar (0x07 validado com card de chamada) |
| Cima | não documentado | 0x06 | Northstar (atende chamada) |
| Centro | 0x18 | 0x18 | better-dash |
| Voltar (atrás da manopla) | **desconhecido** | **desconhecido** | o código original diz que esse botão faz a saída nativa do painel — pode nem chegar ao app |

Todo clique já é registrado: linha dourada "Joystick: …" na aba do painel do app e no log
`Android/data/com.northstar.app/files/diag/ride-*.log`. **Primeiro teste na moto: apertar cada botão,
inclusive o voltar da manopla, e anotar os códigos.**

## Próximos passos

1. **Compilar no PC** (o GitHub Actions ficou horas na fila sem máquina):
   - Instalar o **Android Studio** (traz JDK 21 e Android SDK). Abrir a pasta do projeto uma vez para ele baixar o SDK 36.
   - Terminal na pasta do projeto: `gradlew.bat :app:assembleDebug` (Windows) ou `./gradlew :app:assembleDebug`.
   - APK sai em `app/build/outputs/apk/debug/`.
   - Instalar: celular com **Depuração USB** ligada, cabo, `adb install -r app\build\outputs\apk\debug\app-debug.apk`.
     A chave de debug do PC é diferente da do GitHub: na primeira vez precisa desinstalar o Northstar do celular.
2. **Se o Elon aprovar o simulador, portar o visual redondo** do simulador para `CockpitRenderer.kt` (cards Waze / Deezer / WhatsApp / Google,
   relógio no topo, carrossel com vizinhos menores, telas de Waze, Deezer, WhatsApp e Google).
3. **Botão voltar da manopla**: depois de descobrir o código na moto, colocar no conjunto `BACK` de `CockpitMenu.kt`.
4. **Card Waze**: ler a notificação contínua do Waze durante a rota (próxima curva + distância).
   Hoje o listener ignora notificações não-dispensáveis; criar um caminho só para o pacote `com.waze`.
   Confirmar no S23 se o Waze põe a instrução na notificação.
5. **Card Google**: disparar `Intent.ACTION_VOICE_COMMAND` (o mesmo que o botão do fone Bluetooth faz).
   Android 10+ bloqueia abrir tela a partir do segundo plano: provavelmente precisa da permissão
   "Sobrepor a outros apps" (SYSTEM_ALERT_WINDOW) e do Assistente liberado na tela bloqueada. Testar no S23.
   A resposta do Google sai só no capacete; o painel mostra "Fale agora…".
6. Tradução da interface do app para português com seletor de idioma (pedido antigo do Elon, ainda pendente).
