CREATE TABLE IF NOT EXISTS "loan_actors" (
    id UUID PRIMARY KEY,
    user_id UUID,
    firstname VARCHAR(255),
    lastname VARCHAR(255),
    email VARCHAR(255),
    username VARCHAR(255),
    phone VARCHAR(20),
    image VARCHAR(255),
    is_active BOOLEAN,
    verified BOOLEAN,
    loan_actor_type VARCHAR(50),
    loan_Id UUID
);
