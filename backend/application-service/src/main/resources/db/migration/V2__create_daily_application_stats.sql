
CREATE TABLE daily_application_stats (
     id BIGINT NOT NULL AUTO_INCREMENT,
     user_id CHAR(36) NOT NULL,
     apply_date DATE NOT NULL,
     apply_count INT NOT NULL,

     CONSTRAINT pk_daily_application_stats
         PRIMARY KEY (id),

     CONSTRAINT uk_user_apply_date
         UNIQUE (user_id, apply_date)
);

