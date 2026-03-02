-- blog 테이블
CREATE TABLE blog (
                      id BIGSERIAL PRIMARY KEY,
                      name VARCHAR(100) NOT NULL,
                      url VARCHAR(255) NOT NULL,
                      created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
                      is_deleted BOOLEAN NOT NULL DEFAULT FALSE
);

-- post 테이블
CREATE TABLE post (
                      id BIGSERIAL PRIMARY KEY,
                      blog_id BIGINT NOT NULL,
                      title VARCHAR(200),
                      content TEXT,
                      summarized_content TEXT,
                      post_url VARCHAR(500) UNIQUE NOT NULL,
                      created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
                      summarized_at TIMESTAMPTZ
);

-- 성능을 위한 인덱스
CREATE INDEX idx_post_blog_id ON post(blog_id);
