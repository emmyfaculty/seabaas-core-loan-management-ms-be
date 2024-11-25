package com.bazaratech.seabaas.repository.lms;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.bazaratech.seabaas.model.lms.OverdraftSessionModel;

import java.util.Optional;
import java.util.UUID;
import java.util.List;


@Repository
public interface OverdraftSessionRepository extends JpaRepository<OverdraftSessionModel, UUID> {  

    List<OverdraftSessionModel> findAllByOverdraftId(UUID overdraftId);

    List<OverdraftSessionModel> findAllByStatus(String status);

    List<OverdraftSessionModel> findAllByStatusIn(List<String> statuses);

    //It should only be possible to have one overdraft session at any point in time
    Optional<OverdraftSessionModel> findTop1ByOverdraftIdAndStatusOrderByDateCreatedDesc(UUID id, String status);

    Optional<OverdraftSessionModel> findTop1ByOverdraftIdOrderByDateCreatedDesc(UUID id);
}
