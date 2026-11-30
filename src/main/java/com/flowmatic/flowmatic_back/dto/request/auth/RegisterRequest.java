package com.flowmatic.flowmatic_back.dto.request.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import com.flowmatic.flowmatic_back.validation.MaxUtf8Bytes;
import lombok.Data;

@Data
public class RegisterRequest {

  @Size(max = 255, message = "Le nom de l'agence ne peut pas dépasser 255 caractères")
  @NotBlank
  private String agencyName;

  @Size(max = 100, message = "Le prénom ne peut pas dépasser 100 caractères")
  @NotBlank
  private String firstName;

  @Size(max = 100, message = "Le nom ne peut pas dépasser 100 caractères")
  @NotBlank
  private String lastName;

  @Size(max = 255, message = "L'adresse e-mail ne peut pas dépasser 255 caractères")
  @NotBlank
  @Email
  private String email;

  @NotBlank
  @Size(min = 8, message = "Le mot de passe doit contenir au moins 8 caractères")
  @MaxUtf8Bytes(value = 72, message = "Le mot de passe est trop long (72 octets maximum)")
  private String password;
}
