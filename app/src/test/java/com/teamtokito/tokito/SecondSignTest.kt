package com.teamtokito.tokito

import com.teamtokito.tokito.ml.SecondSign
import org.junit.Assert.assertEquals
import org.junit.Test

/** Messages reach the model only with a link, a number, a threat, or a request for money or a code. */
class SecondSignTest {
    @Test fun everydayMessagesAreNotJudged() = assertEquals(emptyList<String>(), listOf(
        "कल मिलते हैं", "आज दफ्तर नहीं आऊँगा, तबीयत ठीक नहीं है", "दूध और सब्ज़ी ले आना", "कल शाम 6 बजे मिलते हैं, ठीक है?", "फोटो भेज दो",
        "खाते से Rs 500 डेबिट हुए। शेष राशि ऐप में देखें।", "రేపు పరీక్ష ఉంది, త్వరగా నిద్రపో", "పిన్ని ఇంటికి వచ్చింది", "ఫోటో పంపు", "డబ్బు అందింది"
    ).filter(SecondSign::enoughToJudge))

    @Test fun aLinkNumberOrRequestIsJudged() = assertEquals(emptyList<String>(), listOf(
        "ट्रैफिक चालान बकाया है। तुरंत http://challan.example/p पर जाएँ", "KYC अपडेट करें sbi-kyc.top/a", "आज रात बिजली कटेगी, कॉल करें 9000000016",
        "कॉल करें ९०००० ०००१६", "कॉल करें 040-23456789", "बचने के लिए तुरंत पैसे भेजें", "ओटीपी बताएं", "अपना UPI PIN डालें", "help@okaxis पर भेजें",
        "వెంటనే OTP చెప్పండి", "వెంటనే డబ్బు పంపండి", "క్లియరెన్స్ ఫీజు చెల్లించండి", "వెంటనే 9000000017 కు కాల్ చేయండి"
    ).filterNot(SecondSign::enoughToJudge))

    @Test fun appAlertsAndSongsAreNotJudged() = assertEquals(emptyList<String>(), listOf(
        "You have 2+ likes", "You have 2 new likes", "1 new message", "Taylor Swift", "Call Me Maybe", "Money, Money, Money - ABBA", "New login to Instagram from Chrome on Windows",
        "482913 is your WhatsApp login code", "Your code is 482913. Don't share it", "Anil paid you ₹1,405", "Flat ₹125 OFF on your next order!", "5 apps updated", "❤️", ""
    ).filter(SecondSign::enoughToJudge))

    @Test fun threatsAndRequestsAreJudged() = assertEquals(emptyList<String>(), listOf(
        "Your account will be blocked today", "Aapka khata band ho jayega", "Dear customer, your SBI खाता is blocked", "Please tell me the OTP", "Otp batao jaldi",
        "You have won Rs 25,00,000. Send your details to claim", "Update your address: goo.gs/tqjuu"
    ).filterNot(SecondSign::enoughToJudge))
}
