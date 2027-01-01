package com.example.cycloneconnect.data.account

import com.example.cycloneconnect.data.contacts.ContactDatabase
import com.example.cycloneconnect.data.assistance.AssistanceRequestDatabase
import com.example.cycloneconnect.data.volunteer.VolunteerRegistrationDatabase
import android.content.Context
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

/** Deletes the signed-in Firebase account and the app data owned by its UID. */
class AccountDeletionRepository(
    private val context: Context,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    suspend fun deleteAccountWithPassword(password: String) {
        require(password.isNotBlank()) { "Enter your current password to continue." }
        val user = auth.currentUser ?: error("No signed-in account was found.")
        val email = user.email ?: error("The account email is unavailable.")
        val credential = EmailAuthProvider.getCredential(email, password)
        user.reauthenticate(credential).await()
        deleteAuthenticatedAccount(user.uid)
    }

    suspend fun deleteAccountWithGoogle(idToken: String) {
        require(idToken.isNotBlank()) { "Google reauthentication was not completed." }
        val user = auth.currentUser ?: error("No signed-in account was found.")
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        user.reauthenticate(credential).await()
        deleteAuthenticatedAccount(user.uid)
    }

    private suspend fun deleteAuthenticatedAccount(uid: String) {
        val user = auth.currentUser ?: error("Your session has expired. Sign in again.")
        check(user.uid == uid) { "The signed-in account changed. Please try again." }

        // Stop pending uploads, then remove records this account already uploaded.
        androidx.work.WorkManager.getInstance(context).cancelUniqueWork("rescue_sync")
        for (name in listOf("volunteers", "assistance")) {
            val uploaded = firestore.collection(name).whereEqualTo("ownerUid", uid).get().await()
            uploaded.documents.forEach { it.reference.delete().await() }
        }

        // Delete the known cloud structure used by ContactRepository: users/{uid}/contacts/*
        // Delete in chunks to stay below Firestore's 500-write batch limit.
        val contacts = firestore.collection("users")
            .document(uid)
            .collection("contacts")
        while (true) {
            val page = contacts.limit(450).get().await()
            if (page.isEmpty) break
            val batch = firestore.batch()
            page.documents.forEach { batch.delete(it.reference) }
            batch.commit().await()
        }

        // Remove the parent user document after its contacts are gone.
        firestore.collection("users").document(uid).delete().await()

        // Remove only local contacts belonging to this Firebase UID.
        ContactDatabase.getInstance(context).contactDao()
            .deleteAllContactsForOwner(uid)

        // Remove only volunteer and assistance records belonging to this account.
        VolunteerRegistrationDatabase.getInstance(context)
            .volunteerRegistrationDao()
            .deleteAllForOwner(uid)
        AssistanceRequestDatabase.getInstance(context)
            .assistanceRequestDao()
            .deleteAllForOwner(uid)

        // SOS records have no owner, so all of them on this phone are removed.
        com.example.cycloneconnect.data.sos.SosDatabase.getInstance(context)
            .sosRequestDao()
            .deleteAll()

        // Delete Authentication last. If earlier cleanup fails, the account remains
        // available so the user can retry instead of becoming stranded.
        check(auth.currentUser?.uid == uid) {
            "The signed-in account changed during deletion. Please sign in again."
        }
        user.delete().await()
        auth.signOut()
    }
}