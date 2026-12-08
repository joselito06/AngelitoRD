package com.jbncode.angelitord.utils

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.jbncode.angelitord.BuildConfig
import com.jbncode.angelitord.R

/**
 * Utilidad para compartir invitaciones a grupos de Angelito
 * usando intents de Android (open source)
 */
object ShareHelper {

    /** Página de la app en Google Play. */
    const val PLAY_STORE_URL = "https://play.google.com/store/apps/details?id=com.jbncode.angelitord"

    /**
     * Enlace de la invitación: abre la app directo o, si no está instalada,
     * una página con el botón a Google Play. [E-03]
     */
    fun inviteLink(code: String): String = "https://${BuildConfig.INVITE_HOST}/j/$code"

    /**
     * Mensaje de invitación: primero el enlace y después el código. [E-16]
     * @param code código sin guion; en el mensaje va como K7P-QX4.
     */
    private fun generateInvitationMessage(
        context: Context,
        groupName: String,
        adminName: String,
        code: String
    ): String = context.getString(
        R.string.invite_message,
        adminName,
        groupName,
        inviteLink(code),
        InviteCodes.format(code)
    )

    /**
     * Compartir invitación por cualquier app (chooser genérico)
     */
    fun shareInvitation(
        context: Context,
        groupName: String,
        adminName: String,
        code: String
    ) {
        val message = generateInvitationMessage(context, groupName, adminName, code)

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
            putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.invite_subject, groupName))
        }

        context.startActivity(
            Intent.createChooser(intent, context.getString(R.string.invite_chooser))
        )
    }

    /**
     * Compartir específicamente por WhatsApp
     */
    fun shareViaWhatsApp(
        context: Context,
        phoneNumber: String? = null,
        groupName: String,
        adminName: String,
        code: String
    ) {
        val message = generateInvitationMessage(context, groupName, adminName, code)

        try {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                data = if (phoneNumber != null) {
                    // Enviar a un contacto específico
                    Uri.parse("https://api.whatsapp.com/send?phone=$phoneNumber&text=${Uri.encode(message)}")
                } else {
                    // Abrir WhatsApp para elegir contacto
                    Uri.parse("https://wa.me/?text=${Uri.encode(message)}")
                }
                setPackage("com.whatsapp")
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            // Si WhatsApp no está instalado, usar el chooser genérico
            shareInvitation(context, groupName, adminName, code)
        }
    }

    /**
     * Compartir por Email
     */
    fun shareViaEmail(
        context: Context,
        email: String? = null,
        groupName: String,
        adminName: String,
        code: String
    ) {
        val message = generateInvitationMessage(context, groupName, adminName, code)

        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:")
            if (email != null) {
                putExtra(Intent.EXTRA_EMAIL, arrayOf(email))
            }
            putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.invite_subject, groupName))
            putExtra(Intent.EXTRA_TEXT, message)
        }

        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            // Si no hay app de email, usar el chooser genérico
            shareInvitation(context, groupName, adminName, code)
        }
    }

    /**
     * Compartir por SMS
     */
    fun shareViaSMS(
        context: Context,
        phoneNumber: String? = null,
        groupName: String,
        adminName: String,
        code: String
    ) {
        val message = generateInvitationMessage(context, groupName, adminName, code)

        val intent = Intent(Intent.ACTION_VIEW).apply {
            data = if (phoneNumber != null) {
                Uri.parse("sms:$phoneNumber")
            } else {
                Uri.parse("sms:")
            }
            putExtra("sms_body", message)
        }

        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            shareInvitation(context, groupName, adminName, code)
        }
    }

    /**
     * Compartir por Telegram
     */
    fun shareViaTelegram(
        context: Context,
        groupName: String,
        adminName: String,
        code: String
    ) {
        val message = generateInvitationMessage(context, groupName, adminName, code)

        try {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                data = Uri.parse("https://t.me/share/url?url=${Uri.encode("")}&text=${Uri.encode(message)}")
                setPackage("org.telegram.messenger")
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            // Si Telegram no está instalado, usar el chooser genérico
            shareInvitation(context, groupName, adminName, code)
        }
    }

    /**
     * Copiar el código (con guion, K7P-QX4) al portapapeles
     */
    fun copyToClipboard(context: Context, code: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        val clip = android.content.ClipData.newPlainText(
            context.getString(R.string.share_code_clip_label),
            InviteCodes.format(code)
        )
        clipboard.setPrimaryClip(clip)
    }

    /** Copiar el enlace de invitación (https://…/j/K7PQX4) al portapapeles. [E-03, R-10] */
    fun copyInviteLink(context: Context, code: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        clipboard.setPrimaryClip(
            android.content.ClipData.newPlainText(context.getString(R.string.share_code_clip_label), inviteLink(code))
        )
    }

    /**
     * Compartir la aplicación Angelito RD
     */
    fun shareApp(context: Context) {
        val message = context.getString(R.string.share_app_message, PLAY_STORE_URL)

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
            putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.share_app_subject))
        }

        context.startActivity(
            Intent.createChooser(intent, context.getString(R.string.share_app_chooser))
        )
    }

    /**
     * Abrir email de soporte
     */
    fun openSupportEmail(context: Context) {
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:soporte.angelitord@gmail.com")
            putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.support_email_subject))
        }

        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            // Si no hay app de email, mostrar un mensaje
            android.widget.Toast.makeText(
                context,
                context.getString(R.string.common_no_email_app),
                android.widget.Toast.LENGTH_SHORT
            ).show()
        }
    }

    /**
     * Abrir sitio web
     */
    fun openWebsite(context: Context) {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            data = Uri.parse("https://angelitord.com")
        }

        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            android.widget.Toast.makeText(
                context,
                context.getString(R.string.common_no_browser),
                android.widget.Toast.LENGTH_SHORT
            ).show()
        }
    }

}