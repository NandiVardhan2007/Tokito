package com.teamtokito.tokito

import com.teamtokito.tokito.ml.SecondSign
import org.junit.Assert.assertEquals
import org.junit.Test

/** Hindi and Telugu messages reach the model only with a link, a number, or a request for money or a code. */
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

    @Test fun englishIsAlwaysJudged() = assertEquals(emptyList<String>(), listOf(
        "Your account will be blocked today", "Aapka khata band ho jayega", "Dear customer, your SBI खाता is blocked", ""
    ).filterNot(SecondSign::enoughToJudge))
}
