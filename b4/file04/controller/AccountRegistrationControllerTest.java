package com.example.demo.controller;

import com.example.demo.dto.AccountRegistrationRequest;
import com.example.demo.dto.AccountRegistrationResponse;
import com.example.demo.entity.AccountStatus;
import com.example.demo.exception.DuplicateResourceException;
import com.example.demo.exception.GlobalExceptionHandler;
import com.example.demo.service.AccountService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import tools.jackson.databind.ObjectMapper;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Lớp kiểm thử đơn vị (Unit Test) cho tầng Controller sử dụng MockMvc cấu hình Standalone.
 * Kiểm thử toàn diện 100% các kịch bản đầu vào hợp lệ, lỗi, và các trường hợp biên của Validation.
 * 
 * @author ABC Bank - Quality Assurance & Architecture Team
 * @version 2.1
 */
@ExtendWith(MockitoExtension.class)
class AccountRegistrationControllerTest {

    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Mock
    private AccountService accountService;

    @InjectMocks
    private AccountRegistrationController controller;

    private AccountRegistrationRequest validRequest;

    @BeforeEach
    void setUp() {
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setValidator(validator)
                .build();

        validRequest = AccountRegistrationRequest.builder()
                .fullName("NGUYEN VAN HUNG")
                .phone("0987654321")
                .email("hung.nv@gmail.com")
                .citizenId("001203004567")
                .build();
    }

    @Test
    @DisplayName("TC-01: Đăng ký thành công (HTTP 201 Created)")
    void registerAccount_Success_Returns201() throws Exception {
        UUID generatedId = UUID.randomUUID();
        AccountRegistrationResponse mockResponse = AccountRegistrationResponse.builder()
                .accountId(generatedId)
                .accountNumber("ABC1234567890")
                .status(AccountStatus.PENDING)
                .build();

        when(accountService.registerAccount(any(AccountRegistrationRequest.class))).thenReturn(mockResponse);

        mockMvc.perform(post("/api/v1/accounts/onboarding")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accountId").value(generatedId.toString()))
                .andExpect(jsonPath("$.accountNumber").value("ABC1234567890"))
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    @DisplayName("TC-12: Thất bại do trùng lặp tài nguyên (HTTP 409 Conflict)")
    void registerAccount_DuplicateResource_Returns409() throws Exception {
        when(accountService.registerAccount(any(AccountRegistrationRequest.class)))
                .thenThrow(new DuplicateResourceException("Số điện thoại này đã được đăng ký cho một tài khoản khác."));

        mockMvc.perform(post("/api/v1/accounts/onboarding")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.message").value("Số điện thoại này đã được đăng ký cho một tài khoản khác."));
    }

    @Test
    @DisplayName("TC-02: Lỗi Validation Họ tên bị để trống (HTTP 400 Bad Request)")
    void registerAccount_EmptyName_Returns400() throws Exception {
        validRequest.setFullName("");

        mockMvc.perform(post("/api/v1/accounts/onboarding")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.details.fullName").exists()); // Xác nhận có bắt lỗi cho trường fullName
    }

    @Test
    @DisplayName("TC-14: Lỗi Validation Họ tên quá ngắn (HTTP 400 Bad Request)")
    void registerAccount_ShortName_Returns400() throws Exception {
        validRequest.setFullName("NV A"); // 4 ký tự, tối thiểu là 5

        mockMvc.perform(post("/api/v1/accounts/onboarding")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.details.fullName").value("Họ và tên phải từ 5 đến 100 ký tự"));
    }

    @Test
    @DisplayName("TC-16: Lỗi Validation Họ tên vượt quá độ dài tối đa (HTTP 400 Bad Request)")
    void registerAccount_LongName_Returns400() throws Exception {
        validRequest.setFullName("A".repeat(101)); // 101 ký tự, tối đa là 100

        mockMvc.perform(post("/api/v1/accounts/onboarding")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.details.fullName").value("Họ và tên phải từ 5 đến 100 ký tự"));
    }

    @Test
    @DisplayName("TC-03: Lỗi Validation Số điện thoại để trống (HTTP 400 Bad Request)")
    void registerAccount_EmptyPhone_Returns400() throws Exception {
        validRequest.setPhone("");

        mockMvc.perform(post("/api/v1/accounts/onboarding")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.details.phone").exists()); // Xác nhận có bắt lỗi cho trường phone
    }

    @Test
    @DisplayName("TC-07: Lỗi Validation Số điện thoại sai định dạng đầu số VN (HTTP 400 Bad Request)")
    void registerAccount_InvalidPhoneFormat_Returns400() throws Exception {
        validRequest.setPhone("0212345678");

        mockMvc.perform(post("/api/v1/accounts/onboarding")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.details.phone").value("Số điện thoại phải thuộc định dạng Việt Nam (10 chữ số, bắt đầu bằng 03/05/07/08/09)"));
    }

    @Test
    @DisplayName("TC-04: Lỗi Validation Email bị để trống (HTTP 400 Bad Request)")
    void registerAccount_EmptyEmail_Returns400() throws Exception {
        validRequest.setEmail("");

        mockMvc.perform(post("/api/v1/accounts/onboarding")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.details.email").value("Email không được để trống"));
    }

    @Test
    @DisplayName("TC-06: Lỗi Validation Email sai định dạng (HTTP 400 Bad Request)")
    void registerAccount_InvalidEmailFormat_Returns400() throws Exception {
        validRequest.setEmail("sai_dinh_dang_email.com");

        mockMvc.perform(post("/api/v1/accounts/onboarding")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.details.email").value("Địa chỉ email không đúng định dạng"));
    }

    @Test
    @DisplayName("TC-21: Lỗi Validation Email vượt quá độ dài tối đa (HTTP 400 Bad Request)")
    void registerAccount_LongEmail_Returns400() throws Exception {
        // Tạo email dài 101 ký tự nhưng hợp lệ về mặt định dạng (local part 50 ký tự, domain 50 ký tự)
        // để chỉ vi phạm duy nhất ràng buộc @Size(max=100) mà không vi phạm @Email (local part tối đa 64 số).
        validRequest.setEmail("a".repeat(50) + "@" + "b".repeat(46) + ".com"); // 50 + 1 + 46 + 4 = 101 ký tự

        mockMvc.perform(post("/api/v1/accounts/onboarding")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.details.email").value("Email không được vượt quá 100 ký tự"));
    }

    @Test
    @DisplayName("TC-05: Lỗi Validation CCCD bị để trống (HTTP 400 Bad Request)")
    void registerAccount_EmptyCitizenId_Returns400() throws Exception {
        validRequest.setCitizenId("");

        mockMvc.perform(post("/api/v1/accounts/onboarding")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.details.citizenId").value("Số định danh cá nhân (CCCD) không được để trống"));
    }

    @Test
    @DisplayName("TC-17: Lỗi Validation CCCD không đủ 12 chữ số (11 số - HTTP 400 Bad Request)")
    void registerAccount_ShortCitizenId_Returns400() throws Exception {
        validRequest.setCitizenId("12345678901");

        mockMvc.perform(post("/api/v1/accounts/onboarding")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.details.citizenId").value("Số định danh cá nhân (CCCD) không hợp lệ. Phải gồm chính xác 12 chữ số."));
    }

    @Test
    @DisplayName("TC-19: Lỗi Validation CCCD vượt quá 12 chữ số (13 số - HTTP 400 Bad Request)")
    void registerAccount_LongCitizenId_Returns400() throws Exception {
        validRequest.setCitizenId("1234567890123");

        mockMvc.perform(post("/api/v1/accounts/onboarding")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.details.citizenId").value("Số định danh cá nhân (CCCD) không hợp lệ. Phải gồm chính xác 12 chữ số."));
    }
}
