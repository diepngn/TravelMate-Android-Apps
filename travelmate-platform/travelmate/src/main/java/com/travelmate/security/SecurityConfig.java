package com.travelmate.security;

import com.travelmate.service.UserDetailsServiceImpl;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandlerImpl;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;

/**
 * SecurityConfig — Cấu hình bảo mật Spring Security cho TravelMate.
 *
 * Luồng hoạt động:
 *   1. User vào form login /auth/login → nhập email + password
 *   2. Spring Security gọi UserDetailsServiceImpl.loadUserByUsername(email)
 *   3. So sánh password nhập vào (BCrypt) với password trong DB
 *   4. Nếu đúng → gọi CustomAuthSuccessHandler để redirect theo role
 *   5. Nếu sai → redirect về /auth/login?error
 *
 * Phân quyền route hiện tại:
 *   - /admin/**   → chỉ ADMIN
 *   - /partner/** → chỉ PARTNER
 *   - Trang public/user/API được mở có kiểm soát theo từng route bên dưới
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    // Inject UserDetailsService để Spring Security biết cách load user từ DB
    private final UserDetailsServiceImpl userDetailsService;

    // Inject handler redirect theo role sau khi login thành công
    private final CustomAuthSuccessHandler successHandler;
    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final ObjectProvider<ClientRegistrationRepository> clientRegistrationRepository;
    private final boolean googleOAuthEnabled;
    private final List<String> allowedOrigins;

    public SecurityConfig(UserDetailsServiceImpl userDetailsService,
                          CustomAuthSuccessHandler successHandler,
                          JwtAuthenticationFilter jwtAuthenticationFilter,
                          ObjectProvider<ClientRegistrationRepository> clientRegistrationRepository,
                          @Value("${travelmate.oauth2.google.enabled:true}") boolean googleOAuthEnabled,
                          @Value("${travelmate.cors.allowed-origins:http://localhost:5173,http://localhost:3000,http://127.0.0.1:5173,http://10.0.2.2:8080}") String allowedOriginsCsv) {
        this.userDetailsService = userDetailsService;
        this.successHandler = successHandler;
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
        this.clientRegistrationRepository = clientRegistrationRepository;
        this.googleOAuthEnabled = googleOAuthEnabled;
        this.allowedOrigins = Arrays.stream(allowedOriginsCsv.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    /**
     * BCryptPasswordEncoder — Bean mã hóa mật khẩu bằng BCrypt.
     *
     * BCrypt là chuẩn mã hóa password phổ biến nhất hiện nay:
     *   - Tự động thêm "salt" ngẫu nhiên → cùng password mỗi lần hash ra kết quả khác nhau
     *   - Chống rainbow table attack
     *   - KHÔNG bao giờ lưu plain text password trong DB
     *
     * Dùng @Bean để Spring có thể inject vào các chỗ cần (như khi insert user mẫu).
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * DaoAuthenticationProvider — Kết nối UserDetailsService với PasswordEncoder.
     *
     * Provider này làm 2 việc:
     *   1. Gọi userDetailsService.loadUserByUsername(email) để lấy thông tin user từ DB
     *   2. Dùng BCrypt để so sánh password nhập vào với password trong DB
     */
    @SuppressWarnings("deprecation")
    @Bean
    public DaoAuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(userDetailsService);   // đọc user từ DB
        provider.setPasswordEncoder(passwordEncoder());       // so sánh BCrypt password
        return provider;
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOriginPatterns(allowedOrigins);
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept", "Origin", "X-Requested-With"));
        configuration.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", configuration);
        return source;
    }

    /**
     * SecurityFilterChain — Định nghĩa toàn bộ rule bảo mật.
     *
     * Đây là điểm trung tâm cấu hình Spring Security.
     */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   OAuth2LoginSuccessHandler oauth2LoginSuccessHandler) throws Exception {
        http
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            // Tắt CSRF tạm thời để dễ test REST API.
            // Khi production: cần bật lại và thêm CSRF token vào form.
            .csrf(csrf -> csrf.disable())

            // Đăng ký AuthenticationProvider vừa tạo
            .authenticationProvider(authenticationProvider())
            .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)

            // Cấu hình phân quyền route
            .authorizeHttpRequests(auth -> auth

                // REST API v1 (React Web + Android Kotlin App)
                .requestMatchers(HttpMethod.OPTIONS, "/api/**").permitAll()
                .requestMatchers("/api/v1/auth/login", "/api/v1/auth/register", "/api/v1/auth/forgot-password", "/api/v1/auth/google", "/api/v1/auth/google/config").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/v1/home/**", "/api/v1/accommodations/**", "/api/v1/tours/**", "/api/v1/vouchers/**", "/api/v1/travel/**", "/api/v1/news/**", "/api/v1/navigation/**").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/v1/contact/**", "/api/v1/navigation/walking-route", "/api/v1/bookings/quote", "/api/v1/trip-orders/quote").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/voucher/**").permitAll()
                .requestMatchers("/api/v1/bookings/**", "/api/v1/trip-orders/**", "/api/v1/profile/**", "/api/v1/payments/**").hasRole("USER")
                .requestMatchers("/api/v1/partner/**").hasRole("PARTNER")
                .requestMatchers("/api/v1/admin/**").hasRole("ADMIN")
                .requestMatchers("/api/v1/**").authenticated()

                // Static resources & Storage Media (phân tách ảnh công khai vs tệp riêng tư)
                .requestMatchers("/assets/**").permitAll()
                .requestMatchers(HttpMethod.GET,
                        "/media/accommodations/**",
                        "/media/rooms/**",
                        "/media/tours/**",
                        "/media/destinations/**",
                        "/media/vouchers/**",
                        "/media/amenities/**",
                        "/media/banners/**",
                        "/media/travel-posts/**",
                        "/uploads/accommodations/**",
                        "/uploads/rooms/**",
                        "/uploads/vouchers/**",
                        "/uploads/tours/**"
                ).permitAll()
                .requestMatchers(HttpMethod.HEAD,
                        "/media/accommodations/**",
                        "/media/rooms/**",
                        "/media/tours/**",
                        "/media/destinations/**",
                        "/media/vouchers/**",
                        "/media/amenities/**",
                        "/media/banners/**",
                        "/media/travel-posts/**",
                        "/uploads/accommodations/**",
                        "/uploads/rooms/**",
                        "/uploads/vouchers/**",
                        "/uploads/tours/**"
                ).permitAll()
                .requestMatchers(HttpMethod.GET,
                        "/media/private/partner-documents/**",
                        "/media/private/attachments/**"
                ).hasAnyRole("PARTNER", "ADMIN")
                .requestMatchers(HttpMethod.GET, "/media/private/**", "/uploads/avatars/**").authenticated()

                // Trang auth — đăng nhập/đăng ký phải public
                .requestMatchers("/auth/**", "/oauth2/**", "/login/oauth2/**").permitAll()

                // Trang chủ và các trang user — public, không cần đăng nhập
                // /accommodations (danh sách) và /accommodations/{id} (chi tiết) đều public
                // Chỉ /booking mới yêu cầu đăng nhập (cấu hình bên dưới)
                // /error phải public để Spring Boot error page hiển thị được khi có exception
                .requestMatchers("/", "/accommodations", "/accommodations/**", "/tours", "/tours/**", "/travel", "/news",
                                 "/contact", "/contact/submit", "/contact/report", "/vouchers", "/error").permitAll()

                // VNPAY callback routes — KHÔNG cần đăng nhập
                // VNPAY gọi IPN mà không có session user, Return URL cũng vậy
                .requestMatchers("/payment/vnpay-return", "/payment/vnpay-ipn")
                    .permitAll()

                // Chatbot API — public, không cần đăng nhập
                .requestMatchers("/api/chatbot/**").permitAll()

                // Travel posts API — GET public để guest/user xem chi tiết bài viết.
                // Các thao tác thay đổi nội dung phải là ADMIN ngay từ security layer.
                .requestMatchers(HttpMethod.GET, "/api/travel-posts/**").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/travel-posts/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.PUT, "/api/travel-posts/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.DELETE, "/api/travel-posts/**").hasRole("ADMIN")

                // Profile routes — chỉ USER role
                .requestMatchers("/profile", "/profile/**").hasRole("USER")

                // Booking routes — chỉ USER role mới được đặt phòng / xem booking của mình
                // ADMIN và PARTNER không cần dùng luồng này
                .requestMatchers("/booking", "/booking/**", "/tour-booking", "/tour-booking/**",
                                 "/my-bookings", "/my-bookings/**", "/trip-orders", "/trip-orders/**")
                    .hasRole("USER")

                // Payment initiation — chỉ USER (tạo URL VNPAY để redirect)
                .requestMatchers("/payment/vnpay/create/**").hasRole("USER")

                // Admin routes — chỉ tài khoản có role ADMIN mới vào được
                .requestMatchers("/admin/**").hasRole("ADMIN")

                // Partner routes — chỉ tài khoản có role PARTNER mới vào được
                .requestMatchers("/partner/**").hasRole("PARTNER")

                // Các route còn lại phải đăng nhập — không để public hoàn toàn.
                // Nếu có trang public mới cần thêm, hãy thêm vào requestMatchers().permitAll() ở trên.
                .anyRequest().authenticated()
            )

            // Cấu hình Form Login
            .formLogin(form -> form
                .loginPage("/auth/login")                  // trang đăng nhập tùy chỉnh
                .loginProcessingUrl("/auth/login")         // URL nhận POST khi submit form
                .usernameParameter("email")                // tên field email trong form HTML
                .passwordParameter("password")             // tên field password trong form HTML
                .successHandler(successHandler)            // redirect theo role sau login thành công
                .failureUrl("/auth/login?error=true")      // redirect về đây khi sai email/password
                .permitAll()
            )

            // Cấu hình Logout
            .logout(logout -> logout
                .logoutUrl("/auth/logout")                 // URL để logout (GET hoặc POST)
                .logoutSuccessUrl("/auth/login?logout")    // về trang login sau khi logout
                .invalidateHttpSession(true)               // xóa session
                .clearAuthentication(true)                 // xóa thông tin xác thực
                .permitAll()
            )

            // Trang báo lỗi thân thiện khi user/partner truy cập nhầm khu vực Admin,
            // và trả JSON 401/403 cho REST API v1 + media riêng tư thay vì redirect HTML.
            .exceptionHandling(ex -> ex
                .defaultAuthenticationEntryPointFor(
                        (request, response, authException) -> {
                            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                            response.setContentType("application/json;charset=UTF-8");
                            response.getWriter().write("{\"success\":false,\"message\":\"Vui lòng đăng nhập để tiếp tục.\"}");
                        },
                        new org.springframework.security.web.util.matcher.OrRequestMatcher(
                                new AntPathRequestMatcher("/api/v1/**"),
                                new AntPathRequestMatcher("/media/**"),
                                new AntPathRequestMatcher("/uploads/avatars/**")
                        )
                )
                .defaultAuthenticationEntryPointFor(
                        new LoginUrlAuthenticationEntryPoint("/auth/login"),
                        new AntPathRequestMatcher("/**")
                )
                .defaultAccessDeniedHandlerFor(
                        (request, response, accessDeniedException) -> {
                            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                            response.setContentType("application/json;charset=UTF-8");
                            response.getWriter().write("{\"success\":false,\"message\":\"Bạn không có quyền truy cập chức năng này.\"}");
                        },
                        new org.springframework.security.web.util.matcher.OrRequestMatcher(
                                new AntPathRequestMatcher("/api/v1/**"),
                                new AntPathRequestMatcher("/media/**"),
                                new AntPathRequestMatcher("/uploads/avatars/**")
                        )
                )
                .defaultAccessDeniedHandlerFor(
                        webAccessDeniedHandler(),
                        new AntPathRequestMatcher("/**")
                )
            );

        // Google OAuth2 là tính năng optional cho demo.
        // Nếu máy chạy chưa cấu hình Client ID/Secret, không tạo OAuth2 filter để app vẫn start bình thường.
        if (googleOAuthEnabled && clientRegistrationRepository.getIfAvailable() != null) {
            http.oauth2Login(oauth2 -> oauth2
                    .loginPage("/auth/login")
                    .successHandler(oauth2LoginSuccessHandler)
                    .failureUrl("/auth/login?oauth2Error=true")
            );
        }

        return http.build();
    }

    private AccessDeniedHandlerImpl webAccessDeniedHandler() {
        AccessDeniedHandlerImpl handler = new AccessDeniedHandlerImpl();
        handler.setErrorPage("/auth/access-denied");
        return handler;
    }
}
