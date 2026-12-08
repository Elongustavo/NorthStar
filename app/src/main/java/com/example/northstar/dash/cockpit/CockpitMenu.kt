package com.example.northstar.dash.cockpit

import com.example.northstar.media.MediaInfoProvider
import com.example.northstar.media.NotificationInfoProvider

/**
 * Menu de cockpit do painel (v1): uma camada de cards desenhada por cima do mapa e navegada só
 * pelo joystick do guidão. Telas: INÍCIO (cards Música / Mensagens / Mapa), MÚSICA e MENSAGENS.
 *
 * Estado de processo (singleton) porque quem lê é o loop de render (thread Default) e quem escreve
 * é o callback do joystick (Main) — campos @Volatile bastam, as escritas são simples.
 *
 * CÓDIGOS DO JOYSTICK — importante: os valores abaixo vêm do firmware 11.63 (painel do autor do
 * Northstar) e o próprio painel muda o código conforme o modo em que está (mapa vs. música).
 * Por isso cada ação aceita um CONJUNTO de códigos, e há um atalho de reserva (3 cliques rápidos)
 * pra abrir o menu usando só os códigos de zoom, que comprovadamente chegam durante o mapa.
 * Se no painel 2026 algum código for diferente, é só ajustar estes conjuntos — o log de botões
 * ("Joystick: …" na tela do app) mostra o código de cada clique.
 */
object CockpitMenu {

    enum class Page { HOME, MUSIC, MESSAGES }

    // ── Códigos (fw 11.63) ────────────────────────────────────────────────
    private const val UP = 0x06          // cima (atende chamada quando toca)
    private const val DOWN = 0x07        // baixo
    private const val IN = 0x18          // apertar o centro
    private const val MEDIA_RIGHT = 0x09 // direita no modo música do painel
    private const val MEDIA_LEFT = 0x0A  // esquerda no modo música do painel
    // Modo mapa, conforme documentado no better-dash ("09 00 0001 XX"): RIGHT=0x13, LEFT=0x14,
    // DOWN=0x15, CLICK=0x18. Cima não aparece na documentação do modo mapa.
    private const val MAP_RIGHT = 0x13
    private const val MAP_LEFT = 0x14
    private const val MAP_DOWN = 0x15

    private val OPEN = setOf(IN, UP)
    private val NEXT = setOf(MEDIA_RIGHT, MAP_RIGHT)
    private val PREV = setOf(MEDIA_LEFT, MAP_LEFT)
    private val SELECT = setOf(IN, UP)
    private val BACK = setOf(DOWN, MAP_DOWN)

    /** Fecha sozinho depois desse tempo sem mexer, pra nunca ficar preso por cima do mapa. */
    const val IDLE_CLOSE_MS = 15_000L

    /** Atalho de reserva: 3 cliques em até esse intervalo abrem o menu. */
    private const val TRIPLE_WINDOW_MS = 1_200L

    // ── Estado ────────────────────────────────────────────────────────────
    @Volatile private var openFlag = false
    @Volatile var page: Page = Page.HOME; private set
    @Volatile var selected: Int = 0; private set
    @Volatile var messageIndex: Int = 0; private set
    @Volatile private var lastInputMs = 0L
    @Volatile var media: MediaInfoProvider? = null; private set

    private val recentPresses = ArrayDeque<Long>()

    /** Cards da tela inicial, na ordem em que aparecem. */
    val homeItems = listOf("Música", "Mensagens", "Mapa")

    /** Aberto e ainda dentro do tempo de inatividade. */
    fun isOpen(): Boolean {
        if (!openFlag) return false
        if (System.currentTimeMillis() - lastInputMs > IDLE_CLOSE_MS) { openFlag = false; return false }
        return true
    }

    /**
     * Trata um clique do joystick. Devolve um rótulo curto (pro log / tela do app) se o menu usou o
     * clique, ou null se o clique deve seguir o comportamento normal (zoom, música, etc.).
     * Não chamar enquanto uma chamada estiver tocando — atender/recusar tem prioridade.
     */
    fun handle(code: Int, mediaInfo: MediaInfoProvider): String? {
        media = mediaInfo
        val now = System.currentTimeMillis()

        if (!isOpen()) {
            // Atalho de reserva: 3 cliques rápidos de qualquer botão abrem o menu.
            recentPresses.addLast(now)
            while (recentPresses.isNotEmpty() && now - recentPresses.first() > TRIPLE_WINDOW_MS) recentPresses.removeFirst()
            if (code in OPEN || recentPresses.size >= 3) {
                recentPresses.clear()
                open(now)
                return "Menu aberto"
            }
            return null
        }

        lastInputMs = now
        return when (page) {
            Page.HOME -> when (code) {
                in NEXT -> { selected = (selected + 1) % homeItems.size; "Menu: ${homeItems[selected]}" }
                in PREV -> { selected = (selected - 1 + homeItems.size) % homeItems.size; "Menu: ${homeItems[selected]}" }
                in SELECT -> enter(selected)
                in BACK -> { close(); "Menu fechado" }
                // Qualquer código desconhecido avança a seleção — assim o menu sempre responde.
                else -> { selected = (selected + 1) % homeItems.size; "Menu: ${homeItems[selected]} (0x%02X)".format(code) }
            }
            Page.MUSIC -> when (code) {
                in NEXT -> { mediaInfo.skipNext(); "Música: próxima" }
                in PREV -> { mediaInfo.skipPrevious(); "Música: anterior" }
                in SELECT -> { mediaInfo.playPause(); "Música: play/pause" }
                in BACK -> { page = Page.HOME; "Menu: início" }
                else -> "Música (0x%02X)".format(code)
            }
            Page.MESSAGES -> {
                val count = NotificationInfoProvider.history.value.size
                when (code) {
                    in NEXT -> { if (count > 0) messageIndex = (messageIndex + 1) % count; "Mensagem ${messageIndex + 1}/$count" }
                    in PREV -> { if (count > 0) messageIndex = (messageIndex - 1 + count) % count; "Mensagem ${messageIndex + 1}/$count" }
                    in BACK, in SELECT -> { page = Page.HOME; "Menu: início" }
                    else -> "Mensagens (0x%02X)".format(code)
                }
            }
        }
    }

    private fun open(now: Long) {
        openFlag = true
        page = Page.HOME
        selected = 0
        lastInputMs = now
    }

    private fun close() { openFlag = false; page = Page.HOME }

    private fun enter(index: Int): String = when (homeItems[index]) {
        "Música" -> { page = Page.MUSIC; "Menu: Música" }
        "Mensagens" -> { page = Page.MESSAGES; messageIndex = 0; "Menu: Mensagens" }
        else -> { close(); "Menu fechado (mapa)" }
    }

    /**
     * Assinatura do que o menu (e a faixa de notificação) mostram agora. Entra na assinatura do
     * quadro do mapa pra que qualquer mudança aqui force redesenho na hora, mesmo com o mapa parado.
     */
    fun signature(): String {
        val notif = NotificationInfoProvider.current.value
        val bannerOn = notif != null &&
            System.currentTimeMillis() - notif.postedAt in 0..NotificationInfoProvider.DISPLAY_MS
        val base = "N${if (bannerOn) notif!!.key else "-"}"
        if (!isOpen()) return "$base|closed"
        val np = media?.nowPlaying?.value
        val playing = media?.isPlaying() ?: false
        return "$base|$page|$selected|$messageIndex|${NotificationInfoProvider.history.value.size}|${np?.title}|$playing"
    }
}
