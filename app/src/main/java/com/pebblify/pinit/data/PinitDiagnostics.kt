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
        val aggregated = firstPin?.aggregatedPinId ?: error("no pin")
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
        val board = firstBoard ?: error("no board")
        val page = client.boardPins(board.id, "/${board.ownerUsername.ifBlank { session.username }}/${board.slug}/")
        "${page.items.size} pins"
    }
    check("Board sections") {
        val board = firstBoard ?: error("no board")
        "${client.boardSections(board.id).size} sections"
    }
    check("Notifications") {
        val page = client.notifications()
        "${page.items.size} notifications"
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
