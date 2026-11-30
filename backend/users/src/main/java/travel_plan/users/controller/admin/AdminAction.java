package travel_plan.users.controller.admin;

import java.util.List;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import travel_plan.users.dto.response.UserResponse;
import travel_plan.users.service.UsersService;

@RestController
@RequestMapping("/api/users")
public class AdminAction {
    public final UsersService usersService;

    public AdminAction(UsersService usersService) {
        this.usersService = usersService;
    }

    @GetMapping
    public List<UserResponse> getusers() {
        return usersService.getallusers();
    }

    @GetMapping("/{id}")
    public void getuser() {

    }

    @PostMapping()
    public void creatuser() {

    }

    @PutMapping("/{id}")
    public void updateuser() {

    }

    @DeleteMapping("/{id}")
    public void deleteuser() {

    }
}