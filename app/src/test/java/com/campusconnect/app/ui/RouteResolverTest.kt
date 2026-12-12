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
