package dev.sumitmote.order.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;

@Entity
@Table(name = "user_profiles")
public class UserProfile {

    @Id
    private String customerName;

    private String email;

    private String mobile;

    @Column(length = 500)
    private String address;

    @Lob
    @Column(name = "profile_picture", columnDefinition = "CLOB")
    private String profilePicture;

    protected UserProfile() {
    }

    public UserProfile(String customerName, String email, String mobile, String address, String profilePicture) {
        this.customerName = customerName;
        this.email = email;
        this.mobile = mobile;
        this.address = address;
        this.profilePicture = profilePicture;
    }

    public String getCustomerName() {
        return customerName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getMobile() {
        return mobile;
    }

    public void setMobile(String mobile) {
        this.mobile = mobile;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public String getProfilePicture() {
        return profilePicture;
    }

    public void setProfilePicture(String profilePicture) {
        this.profilePicture = profilePicture;
    }
}
