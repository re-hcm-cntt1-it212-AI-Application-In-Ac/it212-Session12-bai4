package com.example.demo.service.impl;

import com.example.demo.dto.AccountRegistrationRequest;
import com.example.demo.dto.AccountRegistrationResponse;
import com.example.demo.entity.Account;
import com.example.demo.entity.AccountStatus;
import com.example.demo.exception.DuplicateResourceException;
import com.example.demo.repository.AccountRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Lớp kiểm thử đơn vị (Unit Test) toàn diện cho lớp AccountServiceImpl.
 * Đảm bảo 100% Code Coverage trên toàn bộ luồng rẽ nhánh và các tình huống kiểm thử biên.
 * 
 * @author ABC Bank - Quality Assurance & Architecture Team
 * @version 2.1
 */
@ExtendWith(MockitoExtension.class)
class AccountServiceImplTest {

    @Mock
    private AccountRepository accountRepository;

    @InjectMocks
    private AccountServiceImpl accountService;

    private AccountRegistrationRequest validRequest;

    @BeforeEach
    void setUp() {
        validRequest = AccountRegistrationRequest.builder()
                .fullName("Nguyen Van Hung")
                .phone("0987654321")
                .email("hung.nv@gmail.com")
                .citizenId("001203004567")
                .build();
    }

    @Test
    @DisplayName("TC-01: Đăng ký mở tài khoản thành công với thông tin hợp lệ hoàn toàn")
    void registerAccount_Success() {
        // Given
        when(accountRepository.existsByPhone(validRequest.getPhone())).thenReturn(false);
        when(accountRepository.existsByCitizenId(validRequest.getCitizenId())).thenReturn(false);
        when(accountRepository.existsByEmail(validRequest.getEmail())).thenReturn(false);
        when(accountRepository.existsByAccountNumber(anyString())).thenReturn(false);

        UUID generatedId = UUID.randomUUID();
        Account savedAccount = Account.builder()
                .accountId(generatedId)
                .accountNumber("ABC1234567890")
                .fullName(validRequest.getFullName().toUpperCase())
                .phone(validRequest.getPhone())
                .email(validRequest.getEmail())
                .citizenId(validRequest.getCitizenId())
                .status(AccountStatus.PENDING)
                .build();

        when(accountRepository.save(any(Account.class))).thenReturn(savedAccount);

        // When
        AccountRegistrationResponse response = accountService.registerAccount(validRequest);

        // Then
        assertNotNull(response);
        assertEquals(generatedId, response.getAccountId());
        assertEquals("ABC1234567890", response.getAccountNumber());
        assertEquals(AccountStatus.PENDING, response.getStatus());

        verify(accountRepository, times(1)).existsByPhone(validRequest.getPhone());
        verify(accountRepository, times(1)).existsByCitizenId(validRequest.getCitizenId());
        verify(accountRepository, times(1)).existsByEmail(validRequest.getEmail());
        verify(accountRepository, times(1)).save(any(Account.class));
    }

    @Test
    @DisplayName("TC-12: Đăng ký thất bại khi Số điện thoại đã tồn tại trên cơ sở dữ liệu")
    void registerAccount_DuplicatePhone_ThrowsException() {
        // Given
        when(accountRepository.existsByPhone(validRequest.getPhone())).thenReturn(true);

        // When & Then
        DuplicateResourceException exception = assertThrows(
                DuplicateResourceException.class,
                () -> accountService.registerAccount(validRequest)
        );

        assertEquals("Số điện thoại này đã được đăng ký cho một tài khoản khác.", exception.getMessage());
        verify(accountRepository, times(1)).existsByPhone(validRequest.getPhone());
        verify(accountRepository, never()).existsByCitizenId(anyString());
        verify(accountRepository, never()).existsByEmail(anyString());
        verify(accountRepository, never()).save(any(Account.class));
    }

    @Test
    @DisplayName("TC-11: Đăng ký thất bại khi Số CCCD đã tồn tại trên cơ sở dữ liệu")
    void registerAccount_DuplicateCitizenId_ThrowsException() {
        // Given
        when(accountRepository.existsByPhone(validRequest.getPhone())).thenReturn(false);
        when(accountRepository.existsByCitizenId(validRequest.getCitizenId())).thenReturn(true);

        // When & Then
        DuplicateResourceException exception = assertThrows(
                DuplicateResourceException.class,
                () -> accountService.registerAccount(validRequest)
        );

        assertEquals("Số CCCD này đã được liên kết với một tài khoản khác.", exception.getMessage());
        verify(accountRepository, times(1)).existsByPhone(validRequest.getPhone());
        verify(accountRepository, times(1)).existsByCitizenId(validRequest.getCitizenId());
        verify(accountRepository, never()).existsByEmail(anyString());
        verify(accountRepository, never()).save(any(Account.class));
    }

    @Test
    @DisplayName("TC-10: Đăng ký thất bại khi Email đã tồn tại trên cơ sở dữ liệu")
    void registerAccount_DuplicateEmail_ThrowsException() {
        // Given
        when(accountRepository.existsByPhone(validRequest.getPhone())).thenReturn(false);
        when(accountRepository.existsByCitizenId(validRequest.getCitizenId())).thenReturn(false);
        when(accountRepository.existsByEmail(validRequest.getEmail())).thenReturn(true);

        // When & Then
        DuplicateResourceException exception = assertThrows(
                DuplicateResourceException.class,
                () -> accountService.registerAccount(validRequest)
        );

        assertEquals("Địa chỉ Email đã được sử dụng cho một tài khoản khác.", exception.getMessage());
        verify(accountRepository, times(1)).existsByPhone(validRequest.getPhone());
        verify(accountRepository, times(1)).existsByCitizenId(validRequest.getCitizenId());
        verify(accountRepository, times(1)).existsByEmail(validRequest.getEmail());
        verify(accountRepository, never()).save(any(Account.class));
    }

    @Test
    @DisplayName("Kiểm thử va chạm số tài khoản: Sinh lại số tài khoản khi bị trùng trong DB")
    void registerAccount_AccountNumberCollision_Retries() {
        // Given
        when(accountRepository.existsByPhone(validRequest.getPhone())).thenReturn(false);
        when(accountRepository.existsByCitizenId(validRequest.getCitizenId())).thenReturn(false);
        when(accountRepository.existsByEmail(validRequest.getEmail())).thenReturn(false);

        // Mô phỏng lần thử 1 bị trùng số tài khoản, lần thử 2 hợp lệ
        when(accountRepository.existsByAccountNumber(anyString()))
                .thenReturn(true)
                .thenReturn(false);

        UUID generatedId = UUID.randomUUID();
        Account savedAccount = Account.builder()
                .accountId(generatedId)
                .accountNumber("ABC0000000002")
                .fullName(validRequest.getFullName().toUpperCase())
                .phone(validRequest.getPhone())
                .email(validRequest.getEmail())
                .citizenId(validRequest.getCitizenId())
                .status(AccountStatus.PENDING)
                .build();

        when(accountRepository.save(any(Account.class))).thenReturn(savedAccount);

        // When
        AccountRegistrationResponse response = accountService.registerAccount(validRequest);

        // Then
        assertNotNull(response);
        assertEquals("ABC0000000002", response.getAccountNumber());
        verify(accountRepository, times(2)).existsByAccountNumber(anyString());
        verify(accountRepository, times(1)).save(any(Account.class));
    }

    @Test
    @DisplayName("Kiểm thử rẽ nhánh: Ném NullPointerException khi Request truyền vào là null")
    void registerAccount_NullRequest_ThrowsNullPointerException() {
        // When & Then
        NullPointerException exception = assertThrows(
                NullPointerException.class,
                () -> accountService.registerAccount(null)
        );
        assertEquals("Dữ liệu yêu cầu đăng ký không được null", exception.getMessage());
    }

    @Test
    @DisplayName("Kiểm thử rẽ nhánh: Ném RuntimeException khi sinh số tài khoản trùng lặp liên tục quá 10 lần")
    void registerAccount_AccountNumberMaxCollision_ThrowsRuntimeException() {
        // Given
        when(accountRepository.existsByPhone(validRequest.getPhone())).thenReturn(false);
        when(accountRepository.existsByCitizenId(validRequest.getCitizenId())).thenReturn(false);
        when(accountRepository.existsByEmail(validRequest.getEmail())).thenReturn(false);
        
        // Luôn trả về true (giả lập trùng lặp liên tục)
        when(accountRepository.existsByAccountNumber(anyString())).thenReturn(true);

        // When & Then
        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> accountService.registerAccount(validRequest)
        );

        assertEquals("Lỗi hệ thống trong việc khởi tạo số tài khoản. Vui lòng thử lại.", exception.getMessage());
        // verify existsByAccountNumber được gọi đúng 10 lần (do lần thứ 11 ném lỗi trước khi gọi DB)
        verify(accountRepository, times(10)).existsByAccountNumber(anyString());
        verify(accountRepository, never()).save(any(Account.class));
    }
}
