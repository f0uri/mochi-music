package com.youssef.mochimusic.data

/**
 * The handle an account owns: generated once on first sign-in, then kept forever.
 *
 * It is derived from the account, not chosen, so a guest never has one and a person cannot
 * pick someone else's. Uniqueness is not decided here: [HandleRegistry] is the seam where the
 * registry is asked whether a handle is already taken, and until that service is wired the
 * default answers "not taken". Nothing else in the app needs to change when it lands.
 */
internal interface HandleRegistry {
    suspend fun isTaken(handle: String): Boolean
}

/** Used until the registry exists. It never claims a handle is taken. */
internal object NoHandleRegistry : HandleRegistry {
    override suspend fun isTaken(handle: String): Boolean = false
}

/**
 * A readable handle from the account itself: the local part of the address, else the display
 * name, lowercased, letters and digits and single dots only, at most 20 characters. A numeric
 * suffix is added when the result is empty, too short, or already taken.
 */
internal suspend fun generateHandle(
    displayName: String,
    email: String,
    registry: HandleRegistry = NoHandleRegistry,
): String {
    val fromEmail = email.substringBefore("@")
    val base = (if (fromEmail.isNotBlank()) fromEmail else displayName)
        .lowercase()
        .map { if (it.isLetterOrDigit()) it else '.' }
        .joinToString("")
        .split('.')
        .filter { it.isNotBlank() }
        .joinToString(".")
        .trim('.')
        .take(20)
        .ifBlank { "listener" }

    if (base.length >= 3 && !registry.isTaken(base)) return base
    for (suffix in 2..9999) {
        val candidate = (base.take(16) + suffix).take(20)
        if (!registry.isTaken(candidate)) return candidate
    }
    return (base.take(14) + System.currentTimeMillis().toString().takeLast(4)).take(20)
}
