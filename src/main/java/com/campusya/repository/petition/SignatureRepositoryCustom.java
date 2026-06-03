package com.campusya.repository.petition;

import com.campusya.domain.petition.Petition;
import com.campusya.domain.user.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface SignatureRepositoryCustom {
    
    Page<Petition> findPetitionsSignedByUser(User user, Pageable pageable);
}
