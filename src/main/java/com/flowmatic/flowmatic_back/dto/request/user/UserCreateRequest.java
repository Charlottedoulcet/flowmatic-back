package com.flowmatic.flowmatic_back.dto.request.user;

import java.util.Set;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import com.flowmatic.flowmatic_back.validation.MaxUtf8Bytes;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class UserCreateRequest {

  @Size(max = 100, message = "Le prénom ne peut pas dépasser 100 caractères")
  @NotBlank(message = "Le prénom est obligatoire")
  private String firstName;

  @Size(max = 100, message = "Le nom ne peut pas dépasser 100 caractères")
  @NotBlank(message = "Le nom est obligatoire")
  private String lastName;

  @Size(max = 255, message = "L'adresse e-mail ne peut pas dépasser 255 caractères")
  @Email(message = "L'adresse e-mail est invalide")
  @NotBlank(message = "L'adresse e-mail est obligatoire")
  private String email;

  @NotBlank(message = "Le mot de passe est obligatoire")
  @Size(min = 8, message = "Le mot de passe doit contenir au moins 8 caractères")
  @MaxUtf8Bytes(value = 72, message = "Le mot de passe est trop long (72 octets maximum)")
  private String password;

  @NotEmpty(message = "Au moins un rôle est requis")
  private Set<String> roles; // ["ADMIN", "EMPLOYEE"] — au moins un rôle requis

}
