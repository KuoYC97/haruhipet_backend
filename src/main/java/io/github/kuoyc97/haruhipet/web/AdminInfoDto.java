package io.github.kuoyc97.haruhipet.web;

public class AdminInfoDto {
    private String adminName;
    private String loginDate;
    private String account;
    private String pk;

    public String getName() {
        return this.adminName;
    }

    public String getLoginDate() {
        return this.loginDate;
    }

    public String getAccount() {
        return this.account;
    }

    public String getPk() {
        return this.pk;
    }

    public void setName(String adminName) {
        this.adminName = adminName;
    }

    public void setLoginDate(String loginDate) {
        this.loginDate = loginDate;
    }

    public void setAccount(String account) {
        this.account = account;
    }

    public void setPk(String pk) {
        this.pk = pk;
    }
}
