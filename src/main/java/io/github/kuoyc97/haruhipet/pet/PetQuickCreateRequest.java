package io.github.kuoyc97.haruhipet.pet;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** 飼主姓名只在手機查無會員時必填，由 PetSvc.quickCreate 檢查。 */
public record PetQuickCreateRequest(
        @Size(max = 20, message = "飼主姓名不可超過 20 個字") String memberName,
        @NotBlank(message = "飼主手機為必填") @Size(max = 10, message = "飼主手機不可超過 10 個字")
                String mobilePhone,
        @NotBlank(message = "毛孩名稱為必填") @Size(max = 48, message = "毛孩名稱不可超過 48 個字") String petName,
        @NotBlank(message = "物種為必填") String speciesUid,
        @Pattern(regexp = "[MF]", message = "性別的值不正確") String sex) {}
