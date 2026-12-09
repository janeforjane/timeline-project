-- Два засеянных пользователя для негативных RLS-тестов (D-08).
-- alice / password1, bob / password2.
INSERT INTO users (login, password_hash)
VALUES ('alice', '$2a$10$CgEgZChVGdW99Tes03Nt7uxH7QhgVM52Ke9U1DD4TL0v0U1gBIwri'),
       ('bob', '$2a$10$dgWxCJ7q42ZpEQ4ZloZgeuxm.6E07MK8jT2UzBvUzz.GyWWYwSwEC');
