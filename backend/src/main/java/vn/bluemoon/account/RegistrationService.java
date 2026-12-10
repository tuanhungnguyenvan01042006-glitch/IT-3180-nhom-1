package vn.bluemoon.account;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RegistrationService {
    private final UserRepository users;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    public RegistrationService(UserRepository users) { this.users = users; }

    @Transactional
    public Long register(RegistrationRequest request) {
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("Mật khẩu không được vượt quá 72 byte UTF-8.");
        }
        String username = request.username().toLowerCase(Locale.ROOT);
        if (users.existsByUsername(username)) throw new DuplicateUsernameException();
        if (users.existsByPhoneNumber(request.phoneNumber())) throw new DuplicatePhoneNumberException();
        User user = new User(username, request.fullName().trim(), request.phoneNumber(), encoder.encode(request.password()));
        return users.saveAndFlush(user).getId();
    }
}
