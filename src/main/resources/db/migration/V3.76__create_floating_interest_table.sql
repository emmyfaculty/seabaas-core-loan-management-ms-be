CREATE TABLE IF NOT EXISTS lm_floating_interest_details (
                                              lm_id UUID DEFAULT uuid_generate_v4() PRIMARY KEY,
                                              lm_product_id UUID,
                                              lm_product_name VARCHAR,
                                              lm_base_interest_rate NUMERIC(10, 2),
                                              lm_offset_rate NUMERIC(10, 2),
                                              lm_record_status BOOLEAN DEFAULT false
);
