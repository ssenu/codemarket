package kr.ac.mjc.codemarket.common.security;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import kr.ac.mjc.codemarket.user.model.User;
import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/** 세션에 저장되는 로그인 사용자. 컨트롤러에서 @AuthenticationPrincipal로 받는다. */
public class UserPrincipal implements UserDetails, CredentialsContainer {

    private final long id;
    private final String email;
    private String passwordHash;
    private final String nickname;
    private final boolean seller;
    private final boolean admin;
    private final boolean locked;

    private UserPrincipal(long id, String email, String passwordHash, String nickname, boolean seller, boolean admin, boolean locked) {
        this.id = id;
        this.email = email;
        this.passwordHash = passwordHash;
        this.nickname = nickname;
        this.seller = seller;
        this.admin = admin;
        this.locked = locked;
    }

    public static UserPrincipal of(User user, boolean seller, boolean locked) {
        return new UserPrincipal(user.getId(), user.getEmail(), user.getPasswordHash(), user.getNickname(), seller, user.isAdmin(), locked);
    }

    public long getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getNickname() {
        return nickname;
    }

    public boolean isSeller() {
        return seller;
    }

    public boolean isAdmin() {
        return admin;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        List<GrantedAuthority> authorities = new ArrayList<>();
        authorities.add(new SimpleGrantedAuthority("ROLE_USER"));
        if (seller) {
            authorities.add(new SimpleGrantedAuthority("ROLE_SELLER"));
        }
        if (admin) {
            authorities.add(new SimpleGrantedAuthority("ROLE_ADMIN"));
        }
        return authorities;
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isAccountNonLocked() {
        return !locked;
    }

    @Override
    public void eraseCredentials() {
        passwordHash = null;
    }

    /** SessionRegistry가 회원별로 세션을 찾을 때 쓴다. */
    @Override
    public boolean equals(Object other) {
        return other instanceof UserPrincipal that && that.id == id;
    }

    @Override
    public int hashCode() {
        return Long.hashCode(id);
    }
}
