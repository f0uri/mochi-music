package com.youssef.mochimusic

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * The app follows the phone until someone picks a language, and then the pick wins.
 */
@RunWith(RobolectricTestRunner::class)
class LocaleStoreTest {

    private val context: Context get() = RuntimeEnvironment.getApplication()

    @Test
    @Config(qualifiers = "ar")
    fun anArabicPhoneGetsArabicWithNoPick() {
        assertNull("nothing should be stored on a fresh install", LocaleStore.stored(context))
        assertEquals(LocaleStore.ARABIC, LocaleStore.read(context))
    }

    @Test
    @Config(qualifiers = "fr")
    fun aPhoneThatIsNotArabicGetsEnglishWithNoPick() {
        assertEquals(LocaleStore.ENGLISH, LocaleStore.read(context))
    }

    @Test
    @Config(qualifiers = "ar")
    fun aPickBeatsThePhone() {
        LocaleStore.write(context, LocaleStore.ENGLISH)
        assertEquals(LocaleStore.ENGLISH, LocaleStore.read(context))
    }

    @Test
    @Config(qualifiers = "fr")
    fun aPickForArabicBeatsAnEnglishPhone() {
        LocaleStore.write(context, LocaleStore.ARABIC)
        assertEquals(LocaleStore.ARABIC, LocaleStore.read(context))
    }
}
