package io.github.kuoyc97.haruhipet.login;

import jakarta.validation.constraints.NotBlank;

public class LoginDto {
    @NotBlank(message = "帳號為必填")
    public String account;

    @NotBlank(message = "密碼為必填")
    public String password;
}
