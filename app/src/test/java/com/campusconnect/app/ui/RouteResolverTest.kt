package com.campusconnect.app.ui

import com.campusconnect.app.data.model.Routes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RouteResolverTest {

    @Test
    fun knownRoutes_resolveToTheirScreens() {
        assertEquals(Destination.Notice("n1"), RouteResolver.resolve(Routes.NOTICE, mapOf(Routes.ARG_ID to "n1")))
        assertEquals(Destination.Event("e1"), RouteResolver.resolve(Routes.EVENT, mapOf(Routes.ARG_ID to "e1")))
        assertEquals(Destination.PublicProfile("u1"), RouteResolver.resolve(Routes.PROFILE, mapOf(Routes.ARG_ID to "u1")))
    }

    @Test
    fun itemAndChatRoutes_resolveToTheirScreens() {
        assertEquals(Destination.LostFound("p1"), RouteResolver.resolve(Routes.LOST_FOUND, mapOf(Routes.ARG_ID to "p1")))
        assertEquals(Destination.Listing("l1"), RouteResolver.resolve(Routes.LISTING, mapOf(Routes.ARG_ID to "l1")))
        assertEquals(
            Destination.Chat("listing_l1_u1"),
            RouteResolver.resolve(Routes.CHAT, mapOf(Routes.ARG_ID to "listing_l1_u1"))
        )
        assertNull(RouteResolver.resolve(Routes.CHAT, emptyMap()))
    }

    @Test
    fun idIsTrimmed() {
        assertEquals(Destination.Notice("n1"), RouteResolver.resolve(Routes.NOTICE, mapOf(Routes.ARG_ID to " n1 ")))
    }

    @Test
    fun missingOrBlankId_resolvesToNothing() {
        assertNull(RouteResolver.resolve(Routes.NOTICE, emptyMap()))
        assertNull(RouteResolver.resolve(Routes.EVENT, mapOf(Routes.ARG_ID to "  ")))
    }

    @Test
    fun unknownOrNullRoute_resolvesToNothing() {
        assertNull(RouteResolver.resolve("doesNotExist", mapOf(Routes.ARG_ID to "x")))
        assertNull(RouteResolver.resolve(null, mapOf(Routes.ARG_ID to "x")))
    }
}
