package com.flowmatic.flowmatic_back.dto.request.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import com.flowmatic.flowmatic_back.validation.MaxUtf8Bytes;
import lombok.Data;

@Data
public class RegisterRequest {

  @NotBlank
  private String agencyName;

  @NotBlank
  private String firstName;

  @NotBlank
  private String lastName;

  @NotBlank
  @Email
  private String email;

  @NotBlank
  @Size(min = 8, message = "Le mot de passe doit contenir au moins 8 caractères")
  @MaxUtf8Bytes(value = 72, message = "Le mot de passe est trop long (72 octets maximum)")
  private String password;
}
