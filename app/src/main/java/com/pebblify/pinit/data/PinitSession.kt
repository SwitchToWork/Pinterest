package com.pebblify.pinit.data

import android.content.SharedPreferences

/**
 * The cookie jar the Pinterest web session lives in.
 *
 * PebbleTube signs in to YouTube by letting the user log in inside a WebView
 * and then keeping the cookies that page earned. Pinit does exactly the same:
 * the WebView's CookieManager hands over the pinterest.com cookie string, this
 * jar stores it, and every resource call carries it back.
 */
class PinitCookieJar {
    private val cookies = LinkedHashMap<String, String>()

    @Synchronized
    fun put(name: String, value: String) {
        if (name.isNotBlank()) cookies[name] = value
    }

    @Synchronized
    fun get(name: String): String? = cookies[name]

    @Synchronized
    fun header(): String = cookies.entries.joinToString("; ") { "${it.key}=${it.value}" }

    /** Reads a `k=v; k=v` header string into the jar. */
    @Synchronized
    fun putAll(header: String) {
        for (part in header.split(";")) {
            val index = part.indexOf('=')
            if (index > 0) put(part.substring(0, index).trim(), part.substring(index + 1).trim())
        }
    }

    /** Reads `Set-Cookie` response headers into the jar. */
    @Synchronized
    fun capture(setCookies: List<String>) {
        for (raw in setCookies) {
            val pair = raw.substringBefore(';')
            val index = pair.indexOf('=')
            if (index > 0) put(pair.substring(0, index).trim(), pair.substring(index + 1).trim())
        }
    }

    @Synchronized
    fun snapshot(): String = header()

    @Synchronized
    fun clear() = cookies.clear()
}

/**
 * Everything about the signed-in Pinterest session that outlives a process:
 * the cookies, the app version hash Pinterest asks for, and who is signed in.
 */
class PinitSession(private val prefs: SharedPreferences) {
    val jar = PinitCookieJar()

    var appVersion: String = DEFAULT_APP_VERSION
    var username: String = prefs.getString(KEY_USERNAME, "").orEmpty()
    var fullName: String = prefs.getString(KEY_FULL_NAME, "").orEmpty()
    var avatarUrl: String = prefs.getString(KEY_AVATAR, "").orEmpty()

    init {
        jar.putAll(prefs.getString(KEY_COOKIES, "").orEmpty())
    }

    /** `_auth=1` is the cookie Pinterest sets on a real login; a guest never has it. */
    fun isLoggedIn(): Boolean = jar.get("_auth") == "1" || username.isNotBlank()

    fun csrf(): String = jar.get("csrftoken").orEmpty()

    /** Takes the cookie string a WebView session ended with and keeps it. */
    fun adoptCookies(header: String) {
        jar.putAll(header)
        persistCookies()
    }

    fun persistCookies() {
        prefs.edit().putString(KEY_COOKIES, jar.snapshot()).apply()
    }

    fun saveProfile(username: String, fullName: String, avatar: String) {
        this.username = username
        this.fullName = fullName
        this.avatarUrl = avatar
        prefs
            .edit()
            .putString(KEY_USERNAME, username)
            .putString(KEY_FULL_NAME, fullName)
            .putString(KEY_AVATAR, avatar)
            .apply()
    }

    /** Forgets the session but keeps app preferences such as the theme. */
    fun signOut() {
        jar.clear()
        username = ""
        fullName = ""
        avatarUrl = ""
        prefs.edit().remove(KEY_COOKIES).remove(KEY_USERNAME).remove(KEY_FULL_NAME).remove(KEY_AVATAR).apply()
    }

    companion object {
        /** Fallback build hash. A fresh bootstrap replaces it with the live one. */
        const val DEFAULT_APP_VERSION = "30c1eaf"

        private const val KEY_COOKIES = "cookies"
        private const val KEY_USERNAME = "username"
        private const val KEY_FULL_NAME = "full_name"
        private const val KEY_AVATAR = "avatar"
    }
}
