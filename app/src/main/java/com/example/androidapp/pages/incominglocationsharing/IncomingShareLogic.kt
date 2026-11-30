package com.example.androidapp.pages.incominglocationsharing

import com.example.androidapp.data.IncomingLocationShare

object IncomingShareLogic {
    /**
     * [current] from the server, plus every share in [shown] that has gone
     * since: it ended, so it stays as "Sharing ended", with nothing left of
     * where they were. Sorted by name.
     */
    fun withEnded(shown: List<IncomingLocationShare>, current: List<IncomingLocationShare>): List<IncomingLocationShare> {
        val live = current.map { it.ownerId }.toSet()
        val ended = shown.filter { it.ownerId !in live }.map {
            IncomingLocationShare(ownerId = it.ownerId, ownerDisplayName = it.ownerDisplayName, ended = true,
                receivedAtElapsed = it.receivedAtElapsed)
        }
        return (current + ended).sortedBy { it.ownerDisplayName.lowercase() }
    }
}
