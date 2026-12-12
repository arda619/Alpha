package com.example.device

import android.Manifest
import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import java.text.Normalizer

data class ContactMatch(
    val name: String,
    val phone: String
)

data class DeviceActionResult(
    val success: Boolean,
    val spokenFeedback: String,
    val needsPermission: String? = null
)

class PhoneControlManager(private val context: Context) {

    fun hasContactsPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

    fun hasCallPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED

    fun playOnSpotify(query: String): DeviceActionResult {
        val cleanQuery = query.trim()
        val pm = context.packageManager
        val spotifyInstalled = runCatching {
            pm.getPackageInfo("com.spotify.music", 0)
            true
        }.getOrDefault(false)

        return try {
            if (cleanQuery.isBlank()) {
                val launchIntent = pm.getLaunchIntentForPackage("com.spotify.music")
                if (launchIntent != null) {
                    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(launchIntent)
                    DeviceActionResult(true, "Spotify açılıyor.")
                } else {
                    openWebUrl("https://open.spotify.com")
                    DeviceActionResult(true, "Spotify uygulaması bulunamadı, web üzerinden açıyorum.")
                }
            } else if (spotifyInstalled) {
                val playIntent = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).apply {
                    setPackage("com.spotify.music")
                    putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*")
                    putExtra(SearchManager.QUERY, cleanQuery)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (playIntent.resolveActivity(pm) != null) {
                    context.startActivity(playIntent)
                    DeviceActionResult(true, "Spotify'da '$cleanQuery' açılıyor.")
                } else {
                    val uriIntent = Intent(Intent.ACTION_VIEW, Uri.parse("spotify:search:${Uri.encode(cleanQuery)}")).apply {
                        setPackage("com.spotify.music")
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(uriIntent)
                    DeviceActionResult(true, "Spotify'da '$cleanQuery' aranıyor.")
                }
            } else {
                openWebUrl("https://open.spotify.com/search/${Uri.encode(cleanQuery)}")
                DeviceActionResult(true, "Spotify yüklü değil, tarayıcıda '$cleanQuery' açılıyor.")
            }
        } catch (e: Exception) {
            DeviceActionResult(false, "Spotify açılırken bir sorun oluştu: ${e.localizedMessage}")
        }
    }

    fun callContactOrNumber(nameQuery: String, explicitPhone: String?): DeviceActionResult {
        val directPhone = explicitPhone?.trim().orEmpty()
        if (directPhone.isNotBlank()) {
            return placeCall(directPhone, nameQuery.ifBlank { directPhone })
        }

        val cleanName = nameQuery.trim()
        if (cleanName.isBlank()) {
            return DeviceActionResult(false, "Kimi aramamı istediğinizi belirtir misiniz?")
        }

        // Check if user actually spoke digits
        val digitsOnly = cleanName.filter { it.isDigit() || it == '+' }
        if (digitsOnly.length >= 4 && digitsOnly.count { it.isDigit() } >= cleanName.replace(" ", "").length - 1) {
            return placeCall(digitsOnly, cleanName)
        }

        if (!hasContactsPermission()) {
            return DeviceActionResult(
                success = false,
                spokenFeedback = "Rehberinizden kişiyi bulabilmem için Rehber izni gerekiyor.",
                needsPermission = Manifest.permission.READ_CONTACTS
            )
        }

        val matches = findContactsByName(cleanName)
        if (matches.isEmpty()) {
            return DeviceActionResult(false, "Rehberde '$cleanName' adına sahip bir kişi bulunamadı.")
        }

        val chosen = matches.first()
        return placeCall(chosen.phone, chosen.name)
    }

    private fun placeCall(phoneNumber: String, displayName: String): DeviceActionResult {
        return try {
            if (hasCallPermission()) {
                val intent = Intent(Intent.ACTION_CALL, Uri.parse("tel:${Uri.encode(phoneNumber)}")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                DeviceActionResult(true, "$displayName aranıyor.")
            } else {
                val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(phoneNumber)}")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(dialIntent)
                DeviceActionResult(
                    success = true,
                    spokenFeedback = "Arama izni olmadığı için $displayName numarasını arama ekranına yazdım.",
                    needsPermission = Manifest.permission.CALL_PHONE
                )
            }
        } catch (e: Exception) {
            DeviceActionResult(false, "Arama başlatılamadı: ${e.localizedMessage}")
        }
    }

    fun installAppFromPlayStore(appName: String): DeviceActionResult {
        val cleanName = appName.trim()
        if (cleanName.isBlank()) {
            return DeviceActionResult(false, "Play Store'da hangi uygulamayı indirmemi istersiniz?")
        }
        return try {
            val marketUri = Uri.parse("market://search?q=${Uri.encode(cleanName)}&c=apps")
            val marketIntent = Intent(Intent.ACTION_VIEW, marketUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (marketIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(marketIntent)
                DeviceActionResult(true, "Google Play Store'da '$cleanName' açılıyor. İndirmek için Yükle butonuna dokunabilirsiniz.")
            } else {
                openWebUrl("https://play.google.com/store/search?q=${Uri.encode(cleanName)}&c=apps")
                DeviceActionResult(true, "Play Store sayfası tarayıcıda '$cleanName' için açılıyor.")
            }
        } catch (e: Exception) {
            DeviceActionResult(false, "Play Store açılamadı: ${e.localizedMessage}")
        }
    }

    fun openInstalledApp(appName: String): DeviceActionResult {
        val clean = normalizeTurkish(appName)
        if (clean.isBlank()) {
            return DeviceActionResult(false, "Hangi uygulamayı açmamı istersiniz?")
        }
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(mainIntent, 0)

        val matched = apps.firstOrNull { resolveInfo ->
            val label = normalizeTurkish(resolveInfo.loadLabel(pm).toString())
            label == clean || label.contains(clean) || clean.contains(label)
        }

        return if (matched != null) {
            val pkg = matched.activityInfo.packageName
            val launch = pm.getLaunchIntentForPackage(pkg)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (launch != null) {
                context.startActivity(launch)
                DeviceActionResult(true, "${matched.loadLabel(pm)} açılıyor.")
            } else {
                DeviceActionResult(false, "${matched.loadLabel(pm)} başlatılamadı.")
            }
        } else {
            DeviceActionResult(false, "Telefonda '$appName' uygulaması bulunamadı. İsterseniz Play Store'dan indirebilirim.")
        }
    }

    fun setTorch(enabled: Boolean): DeviceActionResult {
        return try {
            val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            if (cameraId != null) {
                cm.setTorchMode(cameraId, enabled)
                DeviceActionResult(true, if (enabled) "Fener açıldı." else "Fener kapatıldı.")
            } else {
                DeviceActionResult(false, "Bu cihazda flaş feneri bulunamadı.")
            }
        } catch (e: Exception) {
            DeviceActionResult(false, "Fener kontrol edilemedi: ${e.localizedMessage}")
        }
    }

    fun setAlarm(hourStr: String?, minuteStr: String?, label: String?): DeviceActionResult {
        val hour = hourStr?.toIntOrNull()?.coerceIn(0, 23) ?: 8
        val minute = minuteStr?.toIntOrNull()?.coerceIn(0, 59) ?: 0
        return try {
            val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                putExtra(AlarmClock.EXTRA_HOUR, hour)
                putExtra(AlarmClock.EXTRA_MINUTES, minute)
                putExtra(AlarmClock.EXTRA_MESSAGE, label?.takeIf { it.isNotBlank() } ?: "Alpha Alarm")
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            val hh = hour.toString().padStart(2, '0')
            val mm = minute.toString().padStart(2, '0')
            DeviceActionResult(true, "Saat $hh:$mm için alarm ekranı açılıyor.")
        } catch (e: Exception) {
            DeviceActionResult(false, "Alarm kurulamadı: ${e.localizedMessage}")
        }
    }

    fun webSearch(query: String): DeviceActionResult {
        val clean = query.trim()
        if (clean.isBlank()) return DeviceActionResult(false, "Ne aramamı istersiniz?")
        return try {
            val intent = Intent(Intent.ACTION_WEB_SEARCH).apply {
                putExtra(SearchManager.QUERY, clean)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
            } else {
                openWebUrl("https://www.google.com/search?q=${Uri.encode(clean)}")
            }
            DeviceActionResult(true, "'$clean' için web araması açılıyor.")
        } catch (e: Exception) {
            openWebUrl("https://www.google.com/search?q=${Uri.encode(clean)}")
            DeviceActionResult(true, "'$clean' tarayıcıda aranıyor.")
        }
    }

    fun sendSms(target: String, message: String): DeviceActionResult {
        val cleanTarget = target.trim()
        if (cleanTarget.isBlank()) {
            return DeviceActionResult(false, "Mesajı kime göndermemi istersiniz?")
        }
        val phone = if (cleanTarget.any { it.isDigit() } && cleanTarget.count { it.isDigit() } >= 5) {
            cleanTarget
        } else if (hasContactsPermission()) {
            findContactsByName(cleanTarget).firstOrNull()?.phone
        } else {
            null
        }
        if (phone.isNullOrBlank()) {
            return DeviceActionResult(false, "Rehberde '$cleanTarget' için telefon numarası bulunamadı.")
        }
        return try {
            val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(phone)}")).apply {
                putExtra("sms_body", message)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            DeviceActionResult(true, "$cleanTarget için mesaj ekranı hazırlandı.")
        } catch (e: Exception) {
            DeviceActionResult(false, "Mesaj ekranı açılamadı: ${e.localizedMessage}")
        }
    }

    private fun openWebUrl(url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    private fun findContactsByName(query: String): List<ContactMatch> {
        val normalizedQuery = normalizeTurkish(query)
        val results = mutableListOf<ContactMatch>()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            projection,
            null,
            null,
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
        )?.use { cursor ->
            val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val phoneIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
            while (cursor.moveToNext()) {
                val name = cursor.getString(nameIdx).orEmpty()
                val phone = cursor.getString(phoneIdx).orEmpty().trim()
                if (name.isBlank() || phone.isBlank()) continue
                val normName = normalizeTurkish(name)
                if (normName == normalizedQuery ||
                    normName.contains(normalizedQuery) ||
                    normalizedQuery.split(" ").all { part -> part.isNotBlank() && normName.contains(part) }
                ) {
                    results.add(ContactMatch(name, phone))
                }
            }
        }
        return results.sortedBy {
            val n = normalizeTurkish(it.name)
            when {
                n == normalizedQuery -> 0
                n.startsWith(normalizedQuery) -> 1
                else -> 2
            }
        }
    }

    private fun normalizeTurkish(input: String): String {
        val replaced = input.lowercase()
            .replace('ç', 'c')
            .replace('ğ', 'g')
            .replace('ı', 'i')
            .replace('İ', 'i')
            .replace('ö', 'o')
            .replace('ş', 's')
            .replace('ü', 'u')
        return Normalizer.normalize(replaced, Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .trim()
    }
}
