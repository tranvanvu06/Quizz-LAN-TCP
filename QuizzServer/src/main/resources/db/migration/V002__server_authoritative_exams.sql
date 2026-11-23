-- Additive migration. No legacy row is updated, no old time/password/history is inferred.
-- All BIGINT times are UTC Unix epoch milliseconds. Apply only after backup/review.
CREATE TABLE QuizzSchemaVersion (Version INT PRIMARY KEY, AppliedAt TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP) ENGINE=InnoDB;
CREATE TABLE StudentCredentials (
 UID INT PRIMARY KEY, PasswordHash CHAR(60) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
 CreatedAt BIGINT NOT NULL, CONSTRAINT FK_Credential_Student FOREIGN KEY (UID) REFERENCES Students(UID)
) ENGINE=InnoDB;
CREATE TABLE ExamSessions (
 HostExamID INT PRIMARY KEY, WorkspaceID INT NOT NULL, Port INT NOT NULL, DurationSeconds INT NOT NULL,
 State VARCHAR(16) NOT NULL DEFAULT 'WAITING', StartedAt BIGINT NULL, DeadlineAt BIGINT NULL,
 ListenerEnabled BOOLEAN NOT NULL DEFAULT TRUE, Snapshot JSON NOT NULL,
 CONSTRAINT FK_Session_Host FOREIGN KEY (HostExamID) REFERENCES HostExams(HostExamID),
 CONSTRAINT FK_Session_Workspace FOREIGN KEY (WorkspaceID) REFERENCES Workspaces(WorkspaceID)
) ENGINE=InnoDB;
CREATE TABLE ExamAttempts (
 AttemptID BIGINT PRIMARY KEY AUTO_INCREMENT, HostExamID INT NOT NULL, UID INT NOT NULL,
 State VARCHAR(16) NOT NULL DEFAULT 'ACTIVE', Answers JSON NOT NULL, Revision BIGINT NOT NULL DEFAULT 0,
 JoinedAt BIGINT NOT NULL, ActiveConnectionID CHAR(36) NULL, SuspensionReason VARCHAR(500) NULL,
 Score DECIMAL(4,2) NULL, FinalReason VARCHAR(32) NULL, FinalizedAt BIGINT NULL, SubmissionID INT NULL,
 UNIQUE KEY UQ_Attempt_Student_Session (HostExamID,UID), UNIQUE KEY UQ_Attempt_Submission (SubmissionID),
 CONSTRAINT FK_Attempt_Session FOREIGN KEY (HostExamID) REFERENCES ExamSessions(HostExamID),
 CONSTRAINT FK_Attempt_Student FOREIGN KEY (UID) REFERENCES Students(UID),
 CONSTRAINT FK_Attempt_Submission FOREIGN KEY (SubmissionID) REFERENCES Submissions(SubmissionsID)
) ENGINE=InnoDB;
CREATE TABLE AttemptRequests (
 AttemptID BIGINT NOT NULL, RequestID CHAR(36) NOT NULL, PayloadHash CHAR(64) NOT NULL, AcceptedRevision BIGINT NOT NULL, AcceptedAt BIGINT NOT NULL,
 PRIMARY KEY(AttemptID,RequestID), CONSTRAINT FK_Request_Attempt FOREIGN KEY(AttemptID) REFERENCES ExamAttempts(AttemptID)
) ENGINE=InnoDB;
CREATE TABLE ExamConnections (
 ConnectionID CHAR(36) PRIMARY KEY, ConnectionSeq BIGINT NOT NULL AUTO_INCREMENT UNIQUE, AttemptID BIGINT NOT NULL, SourceIP VARCHAR(45) NOT NULL,
 ConnectedAt BIGINT NOT NULL, LastSeen BIGINT NOT NULL, DisconnectedAt BIGINT NULL, DisconnectReason VARCHAR(32) NULL,
 INDEX IX_Connection_Attempt(AttemptID,ConnectedAt),
 CONSTRAINT FK_Connection_Attempt FOREIGN KEY(AttemptID) REFERENCES ExamAttempts(AttemptID)
) ENGINE=InnoDB;
CREATE TABLE ExamAudit (
 AuditID BIGINT PRIMARY KEY AUTO_INCREMENT, HostExamID INT NOT NULL, AttemptID BIGINT NULL, UID INT NULL,
 ConnectionID CHAR(36) NULL, Actor VARCHAR(160) NOT NULL, EventType VARCHAR(32) NOT NULL,
 EventKey CHAR(36) NULL, ClientAt BIGINT NULL, ReceivedAt BIGINT NOT NULL, Detail VARCHAR(1000) NOT NULL,
 UNIQUE KEY UQ_Client_Event(AttemptID,EventKey), INDEX IX_Audit_Session(HostExamID,ReceivedAt),
 CONSTRAINT FK_Audit_Session FOREIGN KEY(HostExamID) REFERENCES ExamSessions(HostExamID),
 CONSTRAINT FK_Audit_Attempt FOREIGN KEY(AttemptID) REFERENCES ExamAttempts(AttemptID)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
INSERT INTO QuizzSchemaVersion(Version) VALUES(2);
