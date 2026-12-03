
CREATE TABLE users (
       id CHAR(36) NOT NULL,
       email VARCHAR(254) NOT NULL,
       email_verified BOOLEAN NOT NULL DEFAULT FALSE,
       is_login BOOLEAN NOT NULL DEFAULT FALSE,
       created_at DATETIME(6) NOT NULL,
       updated_at DATETIME(6) NOT NULL,

       CONSTRAINT pk_users PRIMARY KEY (id),
       CONSTRAINT uk_users_email UNIQUE (email)
);
