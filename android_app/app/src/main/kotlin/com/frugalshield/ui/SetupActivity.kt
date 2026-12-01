package com.frugalshield.ui

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

/**
 * Minimal setup: explain the zero-network promise, guide the user through
 * notification-listener access, and save the family emergency contact.
 */
class SetupActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (resources.displayMetrics.density * 20).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }
        root.addView(TextView(this).apply {
            text = "🛡️ FrugalShield — घर का साइबर बॉडीगार्ड"
            textSize = 22f
        })
        root.addView(TextView(this).apply {
            text = """
                100% ऑफ़लाइन स्कैम शील्ड — आपका कोई भी मैसेज डिवाइस से बाहर नहीं जाता।
                No SMS, notification text, or telemetry ever leaves this phone.

                यह ऐप 'डिजिटल अरेस्ट', नकली KYC/बिजली, UPI collect-request और नकली
                रिश्तेदार घोटालों से बचाता है।
            """.trimIndent()
            setPadding(0, pad / 2, 0, pad / 2)
        })

        val contact = EditText(this).apply {
            hint = "परिवार का इमरजेंसी नंबर / Family emergency number"
            inputType = android.text.InputType.TYPE_CLASS_PHONE
        }
        root.addView(contact)

        root.addView(Button(this).apply {
            text = "1. सेव करें / Save contact"
            setOnClickListener {
                getSharedPreferences("frugalshield", Context.MODE_PRIVATE)
                    .edit().putString("family_contact", contact.text.toString().trim())
                    .apply()
                Toast.makeText(context, "Saved ✓", Toast.LENGTH_SHORT).show()
            }
        })

        root.addView(Button(this).apply {
            text = "2. नोटिफिकेशन एक्सेस दें / Grant notification access"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
        })

        root.addView(TextView(this).apply {
            text = """
                नोटिफिकेशन एक्सेस देने के बाद यह ऐप SMS/WhatsApp/Telegram संदेशों को
                सिर्फ डिवाइस पर ही जाँचता है। मॉडल (~420MB) Wi-Fi पर एक बार डाउनलोड
                होता है, फिर पूरी तरह ऑफ़लाइन काम करता है।
            """.trimIndent()
            setPadding(0, pad / 2, 0, 0)
        })

        setContentView(android.view.ViewGroup.LayoutParams.MATCH_PARENT.let {
            setContentView(root)
        })
    }

    override fun onResume() {
        super.onResume()
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        val listeners = Settings.Secure.getString(contentResolver, "enabled_notification_listeners") ?: ""
        if (packageName in listeners) {
            Toast.makeText(this, "✅ Guard active — शील्ड सक्रिय", Toast.LENGTH_LONG).show()
        }
    }
}
