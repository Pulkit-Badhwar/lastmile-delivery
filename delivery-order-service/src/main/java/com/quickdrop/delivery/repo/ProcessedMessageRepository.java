package com.quickdrop.delivery.repo;

import com.quickdrop.delivery.messaging.ProcessedMessage;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProcessedMessageRepository extends JpaRepository<ProcessedMessage, String> {}
