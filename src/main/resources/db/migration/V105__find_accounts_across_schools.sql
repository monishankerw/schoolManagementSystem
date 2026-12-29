-- Sign-in without an institute code looks for a username, and a password reset for an email, in all schools.
CREATE INDEX idx_users_username ON users (username);
CREATE INDEX idx_users_email ON users (email);
