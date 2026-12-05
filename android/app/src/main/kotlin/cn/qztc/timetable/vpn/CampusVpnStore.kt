package cn.qztc.timetable.vpn

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/** 插件安装标记与凭据存储；凭据经 Android Keystore 加密后仅保存在本机。 */
class CampusVpnStore(context: Context) {
    private val prefs = context.getSharedPreferences("campus_vpn_plugin", Context.MODE_PRIVATE)

    fun installed() = prefs.getInt("version", 0) > 0
    fun install() = prefs.edit().putInt("version", 1).apply()
    fun delete() {
        prefs.edit().clear().apply()
        runCatching {
            KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry(ALIAS)
        }
        CampusVpnRuntime.cancel()
    }

    fun hasCredentials(): Boolean = prefs.getString("cred", null) != null

    fun saveCredentials(user: String, password: String) {
        require(user.isNotBlank() && password.isNotBlank()) { "账号和密码不能为空" }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
        val bytes = cipher.doFinal(Json.encodeToString(Cred(user.trim(), password)).toByteArray())
        prefs.edit().putString("cred", Base64.encodeToString(cipher.iv + bytes, Base64.NO_WRAP)).apply()
    }

    fun loadCredentials(): Cred? = runCatching {
        val payload = Base64.decode(prefs.getString("cred", null) ?: return null, Base64.NO_WRAP)
        require(payload.size > 12)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(Cipher.DECRYPT_MODE, key(), javax.crypto.spec.GCMParameterSpec(128, payload.copyOfRange(0, 12)))
        }
        Json.decodeFromString<Cred>(cipher.doFinal(payload.copyOfRange(12, payload.size)).toString(Charsets.UTF_8))
    }.getOrNull()

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build())
            generateKey()
        }
    }

    @Serializable
    data class Cred(val user: String, val password: String)

    private companion object { const val ALIAS = "qztc_campus_vpn_v1" }
}

/** VPN 自动登录会话状态；进程级单例，凭据仅在会话期间驻留内存。 */
object CampusVpnRuntime {
    enum class State { IDLE, RUNNING, NEED_SMS, SUCCESS, FAILED }

    private val stateFlow = MutableStateFlow(State.IDLE)
    val state: StateFlow<State> = stateFlow.asStateFlow()
    private val messageFlow = MutableStateFlow("")
    val message = messageFlow.asStateFlow()

    @Volatile var smsCode: String? = null
    @Volatile var user: String = ""
    @Volatile var password: String = ""
    @Volatile var startedAt: Long = 0L
    @Volatile var runningMs: Long = 0L
    @Volatile var lastTickAt: Long = 0L

    fun active() = stateFlow.value == State.RUNNING || stateFlow.value == State.NEED_SMS

    fun begin(user: String, password: String) {
        this.user = user
        this.password = password
        smsCode = null
        startedAt = System.currentTimeMillis()
        runningMs = 0L
        lastTickAt = 0L
        setState(State.RUNNING, "已启动自动登录")
    }

    fun submitSmsCode(code: String) {
        smsCode = code
        setState(State.RUNNING, "验证码已提交")
    }

    fun setState(value: State, msg: String = "") {
        stateFlow.value = value
        if (msg.isNotEmpty()) messageFlow.value = msg
    }

    fun cancel() {
        user = ""
        password = ""
        smsCode = null
        setState(State.IDLE, "")
    }
}
