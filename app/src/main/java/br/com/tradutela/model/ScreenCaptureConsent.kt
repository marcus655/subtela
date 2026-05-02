package br.com.tradutela.model

import android.content.Intent
import android.os.Parcelable
import kotlinx.parcelize.Parcelize

@Parcelize
data class ScreenCaptureConsent(
    val resultCode: Int,
    val data: Intent,
) : Parcelable
