-- HomeHub MySQL / MariaDB Migration V3: Building Documents & Regulations Repository

CREATE INDEX idx_building_docs_pub_cat ON building_documents (published, category, created_at);
