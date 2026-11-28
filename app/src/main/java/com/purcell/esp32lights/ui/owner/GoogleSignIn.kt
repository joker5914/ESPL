package com.purcell.esp32lights.ui.owner

import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseException
import com.purcell.esp32lights.R
import com.purcell.esp32lights.data.LightsRepository
import com.purcell.esp32lights.data.SignInFailure
import com.purcell.esp32lights.data.signInErrorText

/**
 * Shows the Google account picker and signs in to Firebase with the chosen account.
 * Returns null on success (or when the person closed the picker), otherwise text to show.
 * [activityContext] must be an Activity context so the picker can open.
 */
suspend fun signInWithGoogle(activityContext: Context, repo: LightsRepository): String? = try {
    val option = GetSignInWithGoogleOption.Builder(activityContext.getString(R.string.default_web_client_id)).build()
    val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
    val credential = CredentialManager.create(activityContext).getCredential(activityContext, request).credential
    if (credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        repo.signInWithGoogle(GoogleIdTokenCredential.createFrom(credential.data).idToken)
        null
    } else {
        signInErrorText(SignInFailure.OTHER, "unexpected credential type ${credential.type}")
    }
} catch (e: GetCredentialCancellationException) {
    signInErrorText(SignInFailure.CANCELLED, e.message)
} catch (e: NoCredentialException) {
    signInErrorText(SignInFailure.NO_ACCOUNT, e.message)
} catch (e: FirebaseException) {
    signInErrorText(SignInFailure.FIREBASE, e.message)
} catch (e: Exception) {
    signInErrorText(SignInFailure.OTHER, e.message)
}

/** Signs out of Firebase and forgets the chosen Google account, so the picker shows again. */
suspend fun switchGoogleAccount(context: Context, repo: LightsRepository) {
    repo.signOut()
    runCatching { CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest()) }
}
