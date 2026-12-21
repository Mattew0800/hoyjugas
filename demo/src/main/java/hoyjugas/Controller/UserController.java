package hoyjugas.Controller;

import hoyjugas.Config.UserDetailsImpl;
import hoyjugas.DTO.Login.UserResponseDTO;
import hoyjugas.DTO.Login.UserUpdateDTO;
import hoyjugas.DTO.User.AdminUpdateUserRequestDTO;
import hoyjugas.DTO.User.ClientIdRequestDTO;
import hoyjugas.DTO.User.CompleteProfileRequestDTO;
import hoyjugas.DTO.User.UserDetailDTO;
import hoyjugas.Service.AuthService;
import hoyjugas.Service.UserService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/user")
@RequiredArgsConstructor
public class UserController {
    private final UserService userService;
    private final AuthService authService;


    @GetMapping("/me")
    public ResponseEntity<UserResponseDTO> getSelf(@AuthenticationPrincipal UserDetailsImpl me){
        if (me == null) {
            return ResponseEntity.noContent().build();
        }

        return userService.findById(me.getId())
            .map(user -> UserResponseDTO.fromEntity(user, true))
            .map(ResponseEntity::ok)
            .orElse(ResponseEntity.noContent().build());
    }

    @PostMapping("/complete-profile")
    @PreAuthorize("hasRole('USER')")
    public ResponseEntity<UserResponseDTO> completeProfile(@AuthenticationPrincipal UserDetailsImpl me, @Valid @RequestBody CompleteProfileRequestDTO dto) {
        return ResponseEntity.ok(userService.completeProfile(me.getId(), dto));
    }

    @PutMapping("/me/update")
    @PreAuthorize("hasRole('USER')")
    public ResponseEntity<UserResponseDTO> updateSelf(@AuthenticationPrincipal UserDetailsImpl me,@Valid @RequestBody UserUpdateDTO dto, HttpServletResponse response){
        UserResponseDTO result = userService.updateSelf(me.getId(), dto);
        if (result.getToken() != null) {
            authService.setAuthCookie(response, result.getToken());
            result.setToken(null);
        }
        return ResponseEntity.ok(result);
    }

    @PostMapping("/detail")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public ResponseEntity<UserDetailDTO> getUserDetail(@Valid @RequestBody ClientIdRequestDTO dto) {
        return ResponseEntity.ok(userService.getUserDetail(dto.getId()));
    }

    @PostMapping("/admin/update")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<UserResponseDTO> adminUpdateUser(@Valid @RequestBody AdminUpdateUserRequestDTO dto) {
        return ResponseEntity.ok(userService.adminUpdateUser(dto));
    }
}

