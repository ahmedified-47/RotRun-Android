package com.ahmed.rotrun

import com.ahmed.rotrun.logic.ProfilePhoto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProfilePhotoTest {
    @Test
    fun boardNameIsFirstNameAndLastInitial() {
        assertEquals("Ahmed J.", ProfilePhoto.composedName("Ahmed", "Javed"))
        assertEquals("Sara J.", ProfilePhoto.composedName(" Sara ", "Jones"))
    }

    @Test
    fun missingOrEmailNamesAreRejected() {
        assertNull(ProfilePhoto.composedName("", "Javed"))
        assertNull(ProfilePhoto.composedName("Ahmed", ""))
        assertNull(ProfilePhoto.composedName("ahmed@example.com", "Javed"))
        assertNull(ProfilePhoto.boardName("You"))
        assertNull(ProfilePhoto.boardName("name@mail.com"))
        assertEquals("Ahmed J.", ProfilePhoto.boardName("Ahmed J."))
    }

    @Test
    fun publicAvatarUsesTheExistingAvatarsBucket() {
        assertEquals(
            "https://bhndzocphiexxcvbjisn.supabase.co/storage/v1/object/public/avatars/user-1.jpg",
            ProfilePhoto.publicAvatarURL("https://bhndzocphiexxcvbjisn.supabase.co", "user-1"),
        )
    }
}
