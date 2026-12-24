package vn.bluemoon.account;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RegistrationServiceUnitTests {
    private static final String PHONE = "0901234567";
    private final UserRepository users = mock(UserRepository.class);
    private final RegistrationService service = new RegistrationService(users);

    @Test
    void storesNormalizedPendingAccountAtPasswordByteLimit() {
        String password = "\u00e9".repeat(36);
        when(users.saveAndFlush(any(User.class))).thenAnswer(call -> {
            User user = call.getArgument(0);
            assertEquals("bluemoon", ReflectionTestUtils.getField(user, "username"));
            assertEquals("Nguyen Van A", ReflectionTestUtils.getField(user, "fullName"));
            assertEquals(PHONE, ReflectionTestUtils.getField(user, "phoneNumber"));
            assertEquals("PENDING", ReflectionTestUtils.getField(user, "status"));
            String hash = (String) ReflectionTestUtils.getField(user, "passwordHash");
            assertNotEquals(password, hash);
            assertTrue(new BCryptPasswordEncoder().matches(password, hash));
            ReflectionTestUtils.setField(user, "id", 42L);
            return user;
        });

        assertEquals(42L, service.register(new RegistrationRequest("BlueMoon", " Nguyen Van A ", PHONE, password)));
    }

    @Test
    void rejectsCaseInsensitiveDuplicateUsername() {
        when(users.existsByUsername("bluemoon")).thenReturn(true);
        assertThrows(DuplicateUsernameException.class, () -> service.register(request("password123")));
        verify(users, never()).saveAndFlush(any(User.class));
    }

    @Test
    void rejectsDuplicatePhoneForNewUsername() {
        when(users.existsByPhoneNumber(PHONE)).thenReturn(true);
        assertThrows(DuplicatePhoneNumberException.class, () -> service.register(request("password123")));
        verify(users, never()).saveAndFlush(any(User.class));
    }

    @Test
    void rejectsPasswordAboveUtf8ByteLimitBeforeRepositoryAccess() {
        assertThrows(IllegalArgumentException.class, () -> service.register(request("\u00e9".repeat(36) + "a")));
        verifyNoInteractions(users);
    }

    private RegistrationRequest request(String password) {
        return new RegistrationRequest("BlueMoon", "Nguyen Van A", PHONE, password);
    }
}
