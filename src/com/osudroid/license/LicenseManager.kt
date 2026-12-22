package com.osudroid.license

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import ru.nsu.ccfit.zuev.osu.Config

/** Stores the permanent device ID and client-generated, 30-day Arc license key. */
object LicenseManager {

    private const val PREFS_NAME = "arc_license"
    private const val KEY_DEVICE_CODE = "device_code"
    private const val KEY_LICENSE_KEY = "license_key"
    private const val KEY_LICENSE_EXPIRES_AT = "license_expires_at"

    // This is a write-only notification target. The key is generated locally and sent here when the
    // user taps Get key; a Discord webhook cannot return or validate license keys.
    const val WEBHOOK_URL = "https://discord.com/api/webhooks/1584787296899571755/YVyzTQxYLk9BHXAOztqU1n5FwxOchrpjqurJPDEc7MW9WSKoKs3KNMF0pLq6-mpQvasi"

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var appContext: Context? = null

    data class LicenseStatus(
        val deviceCode: String,
        val storedKey: String?,
        val result: LicenseKeys.Result
    ) {
        val valid: Boolean
            get() = result.valid
    }

    @JvmStatic
    fun initialize(context: Context) {
        val app = context.applicationContext
        appContext = app
        getOrCreateDeviceCode(app)
        refreshLicense(app)
    }

    @JvmStatic
    fun getDeviceCode(context: Context): String = getOrCreateDeviceCode(context.applicationContext)

    @JvmStatic
    fun getStoredKey(context: Context): String? = getPrefs(context.applicationContext)
        .getString(KEY_LICENSE_KEY, null)
        ?.takeIf { it.isNotBlank() }

    @JvmStatic
    fun getLicenseStatus(context: Context): LicenseStatus {
        val app = context.applicationContext
        val deviceCode = getOrCreateDeviceCode(app)
        val prefs = getPrefs(app)
        var key = prefs.getString(KEY_LICENSE_KEY, null)?.takeIf { it.isNotBlank() }
        val expiresAt = prefs.getLong(KEY_LICENSE_EXPIRES_AT, 0L)
        if (key != null && (expiresAt == 0L || !LicenseKeys.isValidKeyFormat(key))) {
            // Remove tokens from the retired externally-issued HMAC license system.
            prefs.edit().remove(KEY_LICENSE_KEY).remove(KEY_LICENSE_EXPIRES_AT).apply()
            key = null
        }
        val result = if (key == null || expiresAt == 0L) {
            LicenseKeys.Result(false, 0, "No key detected.")
        } else {
            LicenseKeys.verify(key, expiresAt)
        }
        Config.setArcLicenseValid(result.valid)
        return LicenseStatus(deviceCode, key, result)
    }

    @JvmStatic
    fun refreshLicense(context: Context): LicenseKeys.Result = getLicenseStatus(context).result

    @JvmStatic
    fun isLicensed(context: Context): Boolean = refreshLicense(context).valid

    @JvmStatic
    fun isLicensed(): Boolean = appContext?.let { isLicensed(it) } ?: false

    /**
     * Confirms that the supplied value is the current locally generated key. Keys are not accepted
     * from the old HMAC/bot format; they are issued by tapping Get key on this client.
     */
    @JvmStatic
    fun validateAndStore(context: Context, input: String): LicenseKeys.Result {
        val app = context.applicationContext
        val prefs = getPrefs(app)
        val supplied = normalizeKey(input)
        val stored = prefs.getString(KEY_LICENSE_KEY, null)?.let(::normalizeKey)
        val expiresAt = prefs.getLong(KEY_LICENSE_EXPIRES_AT, 0L)
        val result = when {
            supplied.isEmpty() -> LicenseKeys.Result(false, 0, "No key detected.")
            stored == null || supplied != stored -> LicenseKeys.Result(false, 0, "Key does not match the key generated for this client.")
            else -> LicenseKeys.verify(stored, expiresAt)
        }
        Config.setArcLicenseValid(result.valid)
        if (!result.valid) {
            // A typo should not disable an unexpired key that is already stored on this device.
            getLicenseStatus(app)
        }
        return result
    }

    /** Generate a fresh 30-day key, store it on this device, and send the device/key pair to Discord. */
    @JvmStatic
    fun requestKey(context: Context): String {
        val app = context.applicationContext
        val deviceCode = getOrCreateDeviceCode(app)
        val key = LicenseKeys.generateKey()
        val expiresAt = System.currentTimeMillis() + LicenseKeys.LICENSE_DURATION_MILLIS
        getPrefs(app).edit()
            .putString(KEY_LICENSE_KEY, key)
            .putLong(KEY_LICENSE_EXPIRES_AT, expiresAt)
            .apply()
        Config.setArcLicenseValid(true)
        sendGeneratedKey(deviceCode, key, expiresAt)
        return key
    }

    private fun getPrefs(context: Context) = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun getOrCreateDeviceCode(context: Context): String {
        val prefs = getPrefs(context)
        val existing = prefs.getString(KEY_DEVICE_CODE, null)
        if (existing != null && LicenseKeys.normalizeDeviceCode(existing) != null) {
            val formatted = LicenseKeys.formatDeviceCode(existing)
            if (formatted != existing) prefs.edit().putString(KEY_DEVICE_CODE, formatted).apply()
            return formatted
        }

        val deviceCode = LicenseKeys.generateDeviceCode()
        prefs.edit().putString(KEY_DEVICE_CODE, deviceCode).apply()
        return deviceCode
    }

    private fun normalizeKey(value: String): String = value.trim()
        .uppercase(java.util.Locale.US)
        .replace(Regex("\\s+"), "")

    private fun sendGeneratedKey(deviceCode: String, key: String, expiresAt: Long) {
        val fields = JSONArray()
            .put(field("Device ID", deviceCode))
            .put(field("License key", key))
            .put(field("Expires", java.text.SimpleDateFormat("yyyy-MM-dd HH:mm 'UTC'", java.util.Locale.US).apply {
                timeZone = java.util.TimeZone.getTimeZone("UTC")
            }.format(java.util.Date(expiresAt))))

        val payload = JSONObject()
            .put("embeds", JSONArray().put(
                JSONObject()
                    .put("title", "osu!Arc droid 30-day key generated")
                    .put("color", 0xF37373)
                    .put("fields", fields)
            ))
            .toString()

        val request = Request.Builder()
            .url(WEBHOOK_URL)
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .build()

        try {
            client.newCall(request).enqueue(object : Callback {
                override fun onFailure(call: Call, e: java.io.IOException) {
                    // The generated key remains stored locally if webhook delivery fails.
                }

                override fun onResponse(call: Call, response: Response) {
                    response.close()
                }
            })
        } catch (_: Exception) {
            // Webhook delivery must not interrupt local key activation or gameplay.
        }
    }

    private fun field(name: String, value: String) = JSONObject()
        .put("name", name)
        .put("value", value.take(1024))
        .put("inline", false)

    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
}
