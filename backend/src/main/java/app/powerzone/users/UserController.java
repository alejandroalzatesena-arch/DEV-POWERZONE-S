package app.powerzone.users;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import app.powerzone.common.SecurityUtils;
import app.powerzone.users.dto.RoleChangeRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/me")
    public UserResponse me() {
        return userService.findById(SecurityUtils.currentUserId());
    }

    @PutMapping("/me")
    public UserResponse updateMe(@Valid @RequestBody UpdateProfileRequest request) {
        return userService.updateProfile(SecurityUtils.currentUserId(), request);
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'TRAINER', 'SUPER_ADMIN')")
    public List<UserResponse> list() {
        return userService.findAllByGym(SecurityUtils.currentGymId());
    }

    @PutMapping("/{userId}/role")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<UserResponse> changeRole(@PathVariable long userId,
                                                   @Valid @RequestBody RoleChangeRequest request) {
        return ResponseEntity.ok(userService.changeRole(SecurityUtils.currentGymId(), userId, request.role()));
    }

    @PutMapping("/{userId}/active")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public UserResponse setActive(@PathVariable long userId, @RequestBody java.util.Map<String, Boolean> body) {
        boolean active = Boolean.TRUE.equals(body.get("active"));
        return userService.setActive(SecurityUtils.currentGymId(), userId, active);
    }
}
