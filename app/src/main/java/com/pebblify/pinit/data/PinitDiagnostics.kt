package com.pebblify.pinit.data

/** One endpoint checked against the live account: what it is, whether it answered, and what it said. */
data class DiagnosticResult(
    val label: String,
    val ok: Boolean,
    val detail: String,
)

/**
 * Calls every endpoint Pinit uses, one after another, so a broken one can be named instead of
 * guessed at. A failure carries Pinterest's own HTTP code and the resource that answered it.
 */
suspend fun runDiagnostics(client: PinterestClient, session: PinitSession): List<DiagnosticResult> {
    val results = mutableListOf<DiagnosticResult>()

    suspend fun check(label: String, block: suspend () -> String) {
        val result =
            try {
                DiagnosticResult(label, true, block())
            } catch (e: Exception) {
                DiagnosticResult(label, false, e.message ?: "failed")
            }
        results.add(result)
    }

    var firstPin: Pin? = null
    var firstBoard: Board? = null
    var publicBoard: Board? = null

    check("Account") {
        val me = client.me()
        "signed in as @${me.username}"
    }
    check("Home feed") {
        val page = client.homeFeed()
        firstPin = page.items.firstOrNull()
        "${page.items.size} pins"
    }
    check("Search") {
        val page = client.searchPins("home")
        "${page.items.size} pins"
    }
    check("Board search") {
        val boards = client.searchBoards("home").items
        publicBoard = boards.firstOrNull()
        "${boards.size} boards"
    }
    check("Typeahead") {
        val suggestions = client.typeahead("home")
        "${suggestions.size} suggestions"
    }
    check("Pin closeup") {
        val id = firstPin?.id ?: error("no pin to open")
        val pin = client.pin(id)
        pin.title.ifBlank { pin.id }
    }
    check("Comments") {
        // A home-feed pin can come without its aggregated id; the closeup call carries it, so
        // ask for the pin itself before giving up on the check.
        val aggregated =
            firstPin?.aggregatedPinId
                ?: firstPin?.let { runCatching { client.pin(it.id).aggregatedPinId }.getOrNull() }
                ?: error("no pin with comments")
        "${client.comments(aggregated).size} comments"
    }
    check("Related (More to explore)") {
        val id = firstPin?.id ?: error("no pin")
        "${client.related(id).items.size} pins"
    }
    check("Boards") {
        val boards = client.boards(session.username)
        firstBoard = boards.firstOrNull()
        "${boards.size} boards"
    }
    check("Board pins") {
        val board = firstBoard ?: publicBoard ?: error("no board")
        val page = client.boardPins(board.id, "/${board.ownerUsername.ifBlank { session.username }}/${board.slug}/")
        "${page.items.size} pins"
    }
    check("Board sections") {
        val board = firstBoard ?: publicBoard ?: error("no board")
        "${client.boardSections(board.id).size} sections"
    }
    check("Notifications") {
        // Pinterest has moved this feed more than once; the page falls back to the pins of the
        // accounts followed, and the check follows the same path so it names what really answers.
        try {
            "${client.notifications().items.size} notifications"
        } catch (e: Exception) {
            val who = session.username
            val following = client.following(who).take(3)
            val pins = following.flatMap { runCatching { client.userPins(it.username).items }.getOrDefault(emptyList()) }
            if (pins.isEmpty()) error(e.message ?: "notification feed refused")
            "feed refused (${e.message}); ${pins.size} pins from followed accounts instead"
        }
    }
    check("Profile") {
        val user = client.user(session.username)
        "${user.pins} pins, ${user.followers} followers"
    }
    check("Profile pins") {
        val page = client.userPins(session.username)
        "${page.items.size} pins"
    }
    check("Followers") {
        "${client.followers(session.username).size} followers"
    }
    check("Following") {
        "${client.following(session.username).size} following"
    }
    return results
}
