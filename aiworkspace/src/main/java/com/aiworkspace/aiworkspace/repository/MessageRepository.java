package com.aiworkspace.aiworkspace.repository;

import com.aiworkspace.aiworkspace.entity.Message;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface MessageRepository extends JpaRepository<Message, UUID> {

    List<Message> findByConversation_IdOrderByCreatedAtAsc(UUID conversationId);

    void deleteByConversation_Id(UUID conversationId);

    @Query(value = """
            SELECT m.id AS messageId,
                   m.conversation_id AS conversationId,
                   c.title AS conversationTitle,
                   m.role AS role,
                   m.created_at AS createdAt,
                   ts_rank(m.content_tsv, plainto_tsquery('english', :query)) AS rank,
                   ts_headline('english', m.content, plainto_tsquery('english', :query),
                               'MaxWords=30, MinWords=10, MaxFragments=1') AS snippet
            FROM messages m
            JOIN conversations c ON c.id = m.conversation_id
            WHERE c.workspace_id = :workspaceId
              AND m.content_tsv @@ plainto_tsquery('english', :query)
            ORDER BY rank DESC
            """, nativeQuery = true)
    List<MessageSearchProjection> searchMessages(@Param("workspaceId") UUID workspaceId,
                                                 @Param("query") String query);
}