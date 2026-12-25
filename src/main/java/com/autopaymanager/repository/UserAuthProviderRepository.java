package com.autopaymanager.repository;

import com.autopaymanager.entity.AuthProviderType;
import com.autopaymanager.entity.UserAuthProvider;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface UserAuthProviderRepository extends JpaRepository<UserAuthProvider, Long> {

    @EntityGraph(attributePaths = {"user"})
    Optional<UserAuthProvider> findByProviderAndProviderSubject(AuthProviderType provider, String providerSubject);

    @EntityGraph(attributePaths = {"user"})
    Optional<UserAuthProvider> findByUserIdAndProvider(Long userId, AuthProviderType provider);

    List<UserAuthProvider> findByUserId(Long userId);
}
