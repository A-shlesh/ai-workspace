package com.aiworkspace.aiworkspace.repository;

import com.aiworkspace.aiworkspace.entity.Conversation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ConversationRepository extends JpaRepository<Conversation, UUID> {

    List<Conversation> findByWorkspace_IdOrderByCreatedAtDesc(UUID workspaceId);

    Optional<Conversation> findByIdAndWorkspace_Id(UUID id, UUID workspaceId);
}