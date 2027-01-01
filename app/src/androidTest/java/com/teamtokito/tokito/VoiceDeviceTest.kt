package com.teamtokito.tokito

import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.teamtokito.tokito.voice.NeuralTts
import com.teamtokito.tokito.voice.Spoken
import com.teamtokito.tokito.voice.VoiceCatalog
import com.teamtokito.tokito.voice.VoiceGender
import com.teamtokito.tokito.voice.VoiceLang
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** The natural voices on a real audio device. Needs both voice packs downloaded in the app. */
@RunWith(AndroidJUnit4::class)
class VoiceDeviceTest {
    private lateinit var tts: NeuralTts

    @Before fun open() {
        tts = NeuralTts(InstrumentationRegistry.getInstrumentation().targetContext)
        assumeTrue("the voice packs are not downloaded", VoiceCatalog.all.all(tts::available))
    }

    @After fun close() = tts.release()

    private suspend fun timed(text: String, voice: com.teamtokito.tokito.voice.NeuralVoice): Long {
        val start = SystemClock.elapsedRealtime()
        tts.speak(text, voice)
        return SystemClock.elapsedRealtime() - start
    }

    @Test fun everyVoiceSpeaksItsSampleAndAShortReply() = runBlocking {
        val yes = mapOf(VoiceLang.EN to "Yes.", VoiceLang.HI to "हाँ।", VoiceLang.TE to "అవును.")
        for (voice in VoiceCatalog.all) {
            val sample = timed(VoiceCatalog.sample(voice.lang), voice)
            val short = timed(yes.getValue(voice.lang), voice)
            Log.i("VoiceDeviceTest", "${voice.lang} ${voice.gender}: sample $sample ms, short reply $short ms")
            assertTrue("${voice.lang} ${voice.gender} said its sample in $sample ms", sample in 1500..20_000)
            assertTrue("${voice.lang} ${voice.gender} got stuck on a short reply: $short ms", short in 150..3000)
        }
    }

    @Test fun aNewSentenceReplacesTheOldOne() = runBlocking {
        val voice = VoiceCatalog.find(VoiceLang.EN, VoiceGender.Female)
        timed("Ready.", voice) // loads the voice
        val long = launch { tts.speak("This is a very long sentence. ".repeat(12), voice) }
        delay(1200)
        tts.stop()
        val next = timed("Stopped.", voice)
        long.join()
        assertTrue("the old sentence kept the voice busy for $next ms", next < 4000)
    }

    @Test fun numbersAreWrittenOutInTheVoicesLanguage() {
        assertEquals("one thousand two hundred forty rupees", Spoken.text("₹1,240", VoiceLang.EN))
        val hindi = Spoken.text("₹1,240", VoiceLang.HI)
        assertTrue(hindi, hindi.endsWith("रुपये") && hindi.none(Char::isDigit) && hindi.startsWith("एक"))
    }
}
