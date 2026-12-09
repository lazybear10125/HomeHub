-- HomeHub PostgreSQL Migration V3: Building Documents & Regulations Repository

CREATE TABLE IF NOT EXISTS building_documents (
    id BIGSERIAL PRIMARY KEY,
    title VARCHAR(200) NOT NULL,
    category VARCHAR(40) NOT NULL,
    description VARCHAR(500),
    content_summary VARCHAR(2000),
    file_name VARCHAR(255) NOT NULL,
    stored_path VARCHAR(500) NOT NULL,
    content_type VARCHAR(100),
    file_size BIGINT NOT NULL DEFAULT 0,
    published BOOLEAN NOT NULL DEFAULT true,
    uploaded_by_user_id BIGINT REFERENCES users(id),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_building_docs_pub_cat ON building_documents (published, category, created_at DESC);
