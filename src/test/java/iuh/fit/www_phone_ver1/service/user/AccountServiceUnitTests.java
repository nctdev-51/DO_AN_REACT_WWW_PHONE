package iuh.fit.www_phone_ver1.service.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import iuh.fit.www_phone_ver1.dto.user.AddressForm;
import iuh.fit.www_phone_ver1.dto.user.PasswordForm;
import iuh.fit.www_phone_ver1.dto.user.ProfileForm;
import iuh.fit.www_phone_ver1.entity.AccountToken;
import iuh.fit.www_phone_ver1.entity.Address;
import iuh.fit.www_phone_ver1.entity.User;
import iuh.fit.www_phone_ver1.repository.AccountTokenRepository;
import iuh.fit.www_phone_ver1.repository.AddressRepository;
import iuh.fit.www_phone_ver1.repository.UserRepository;
import iuh.fit.www_phone_ver1.service.order.AddressDirectory;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
@SuppressWarnings({"unused", "SpellCheckingInspection"})
class AccountServiceUnitTests {

  @Mock private UserRepository users;
  @Mock private AddressRepository addresses;
  @Mock private PasswordEncoder passwords;
  @Mock private AccountTokenRepository tokens;
  @Mock private AddressDirectory directory;

  @InjectMocks private AccountService accountService;

  @Nested
  @DisplayName("User Retrieval & Profile")
  class UserProfileTests {

    @Test
    @DisplayName("user: returns user when found by email")
    void user_found_returnsUser() {
      User user = new User();
      user.setEmail("test@ptv.vn");
      when(users.findByEmail("test@ptv.vn")).thenReturn(Optional.of(user));

      User actual = accountService.user("test@ptv.vn");

      assertThat(actual).isEqualTo(user);
    }

    @Test
    @DisplayName("user: throws IllegalArgumentException when email not found")
    void user_notFound_throwsException() {
      when(users.findByEmail("unknown@ptv.vn")).thenReturn(Optional.empty());

      assertThatThrownBy(() -> accountService.user("unknown@ptv.vn"))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessage("Không tìm thấy tài khoản.");
    }

    @Test
    @DisplayName("updateProfile: trims fullName and updates phone number")
    void updateProfile_trimsAndSaves() {
      User user = new User();
      user.setEmail("test@ptv.vn");
      when(users.findByEmail("test@ptv.vn")).thenReturn(Optional.of(user));

      ProfileForm form = new ProfileForm();
      form.setFullName("  Nguyen Van A  ");
      form.setPhone("0987654321");

      accountService.updateProfile("test@ptv.vn", form);

      assertThat(user.getFullName()).isEqualTo("Nguyen Van A");
      assertThat(user.getPhone()).isEqualTo("0987654321");
    }
  }

  @Nested
  @DisplayName("Change Password")
  class ChangePasswordTests {

    @Test
    @DisplayName("changePassword: throws when current password does not match")
    void changePassword_wrongCurrentPassword_throws() {
      User user = new User();
      user.setPassword("encoded_old");
      when(users.lockByEmail("test@ptv.vn")).thenReturn(Optional.of(user));
      when(passwords.matches("wrong_pw", "encoded_old")).thenReturn(false);

      PasswordForm form = new PasswordForm();
      form.setCurrentPassword("wrong_pw");
      form.setNewPassword("newPassword123");
      form.setConfirmPassword("newPassword123");

      assertThatThrownBy(() -> accountService.changePassword("test@ptv.vn", form))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessage("Mật khẩu hiện tại không đúng.");
    }

    @Test
    @DisplayName("changePassword: throws when confirm password does not match")
    void changePassword_mismatchedConfirm_throws() {
      User user = new User();
      user.setPassword("encoded_old");
      when(users.lockByEmail("test@ptv.vn")).thenReturn(Optional.of(user));
      when(passwords.matches("correct_pw", "encoded_old")).thenReturn(true);

      PasswordForm form = new PasswordForm();
      form.setCurrentPassword("correct_pw");
      form.setNewPassword("newPassword123");
      form.setConfirmPassword("differentPassword123");

      assertThatThrownBy(() -> accountService.changePassword("test@ptv.vn", form))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessage("Mật khẩu xác nhận không khớp.");
    }

    @Test
    @DisplayName("changePassword: throws when new password exceeds 72 UTF-8 bytes")
    void changePassword_passwordTooLong_throws() {
      User user = new User();
      user.setPassword("encoded_old");
      when(users.lockByEmail("test@ptv.vn")).thenReturn(Optional.of(user));
      when(passwords.matches("correct_pw", "encoded_old")).thenReturn(true);

      String tooLong = "A".repeat(73);
      PasswordForm form = new PasswordForm();
      form.setCurrentPassword("correct_pw");
      form.setNewPassword(tooLong);
      form.setConfirmPassword(tooLong);

      assertThatThrownBy(() -> accountService.changePassword("test@ptv.vn", form))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessage("Mật khẩu tối đa 72 byte UTF-8.");
    }

    @Test
    @DisplayName("changePassword: happy path encodes password and revokes reset tokens")
    void changePassword_success_updatesPasswordAndRevokesTokens() {
      User user = new User();
      user.setId(5L);
      user.setPassword("encoded_old");
      when(users.lockByEmail("test@ptv.vn")).thenReturn(Optional.of(user));
      when(passwords.matches("correct_pw", "encoded_old")).thenReturn(true);
      when(passwords.encode("newValidPassword123")).thenReturn("encoded_new");

      AccountToken token = new AccountToken();
      when(tokens.findByUser_IdAndPurposeAndConsumedAtIsNull(5L, AccountToken.Purpose.RESET_PASSWORD))
          .thenReturn(List.of(token));

      PasswordForm form = new PasswordForm();
      form.setCurrentPassword("correct_pw");
      form.setNewPassword("newValidPassword123");
      form.setConfirmPassword("newValidPassword123");

      accountService.changePassword("test@ptv.vn", form);

      assertThat(user.getPassword()).isEqualTo("encoded_new");
      assertThat(token.getConsumedAt()).isNotNull();
    }
  }

  @Nested
  @DisplayName("Address Management")
  class AddressManagementTests {

    @Test
    @DisplayName("saveAddress: throws when adding more than 10 addresses")
    void saveAddress_limit10_throws() {
      User user = new User();
      when(users.lockByEmail("test@ptv.vn")).thenReturn(Optional.of(user));

      List<Address> tenAddresses = new ArrayList<>();
      for (int i = 0; i < 10; i++) tenAddresses.add(new Address());
      when(addresses.findByUser_EmailOrderByDefaultAddressDescIdDesc("test@ptv.vn"))
          .thenReturn(tenAddresses);

      AddressForm form = new AddressForm();
      assertThatThrownBy(() -> accountService.saveAddress("test@ptv.vn", null, form))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessage("Tối đa 10 địa chỉ.");
    }

    @Test
    @DisplayName("saveAddress: throws when updating non-existent address id")
    void saveAddress_nonExistent_throws() {
      User user = new User();
      when(users.lockByEmail("test@ptv.vn")).thenReturn(Optional.of(user));
      when(addresses.findByUser_EmailOrderByDefaultAddressDescIdDesc("test@ptv.vn"))
          .thenReturn(List.of());
      when(addresses.findByIdAndUser_Email(999L, "test@ptv.vn")).thenReturn(Optional.empty());

      AddressForm form = new AddressForm();
      assertThatThrownBy(() -> accountService.saveAddress("test@ptv.vn", 999L, form))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessage("Không tìm thấy địa chỉ.");
    }

    @Test
    @DisplayName("saveAddress: sets default and unsets previous default addresses")
    void saveAddress_newDefault_resetsPreviousDefault() {
      User user = new User();
      when(users.lockByEmail("test@ptv.vn")).thenReturn(Optional.of(user));

      Address oldDefault = new Address();
      oldDefault.setDefaultAddress(true);
      List<Address> existing = List.of(oldDefault);
      when(addresses.findByUser_EmailOrderByDefaultAddressDescIdDesc("test@ptv.vn"))
          .thenReturn(existing);

      AddressForm form = new AddressForm();
      form.setRecipientName("  Nguyen Van B  ");
      form.setPhone("0912345678");
      form.setLine("  123 Nguyen Trai  ");
      form.setDefaultAddress(true);

      accountService.saveAddress("test@ptv.vn", null, form);

      assertThat(oldDefault.isDefaultAddress()).isFalse();
      verify(addresses).save(any(Address.class));
    }

    @Test
    @DisplayName("deleteAddress: throws when address not found")
    void deleteAddress_notFound_throws() {
      User user = new User();
      when(users.lockByEmail("test@ptv.vn")).thenReturn(Optional.of(user));
      when(addresses.findByIdAndUser_Email(888L, "test@ptv.vn")).thenReturn(Optional.empty());

      assertThatThrownBy(() -> accountService.deleteAddress("test@ptv.vn", 888L))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessage("Không tìm thấy địa chỉ.");
    }

    @Test
    @DisplayName("deleteAddress: deletes address and promotes next address if deleted was default")
    void deleteAddress_wasDefault_promotesNext() {
      User user = new User();
      when(users.lockByEmail("test@ptv.vn")).thenReturn(Optional.of(user));

      Address target = new Address();
      target.setId(10L);
      target.setDefaultAddress(true);
      when(addresses.findByIdAndUser_Email(10L, "test@ptv.vn")).thenReturn(Optional.of(target));

      Address nextAddress = new Address();
      nextAddress.setId(11L);
      nextAddress.setDefaultAddress(false);
      when(addresses.findByUser_EmailOrderByDefaultAddressDescIdDesc("test@ptv.vn"))
          .thenReturn(List.of(nextAddress));

      accountService.deleteAddress("test@ptv.vn", 10L);

      verify(addresses).delete(target);
      verify(addresses).flush();
      assertThat(nextAddress.isDefaultAddress()).isTrue();
    }
  }
}
