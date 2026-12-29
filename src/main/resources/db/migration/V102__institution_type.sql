-- One installation serves schools, colleges and coaching centres. The type decides the wording and the starting classes.
ALTER TABLE schools ADD COLUMN institution_type VARCHAR(20) NOT NULL DEFAULT 'SCHOOL';
