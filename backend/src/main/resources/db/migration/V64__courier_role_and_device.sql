-- O entregador (ADR 0016, seção 6; RF47, D3.1): o papel COURIER na equipe e o aparelho COURIER, o
-- celular do próprio motoboy. Os CHECKs da V3 e da V6 não tinham nome; o Postgres os chamou de
-- membership_role_check e device_type_check.
ALTER TABLE membership DROP CONSTRAINT membership_role_check;
ALTER TABLE membership ADD CONSTRAINT membership_role_check
    CHECK (role IN ('OWNER', 'MANAGER', 'STAFF', 'KITCHEN', 'COURIER'));

ALTER TABLE device DROP CONSTRAINT device_type_check;
ALTER TABLE device ADD CONSTRAINT device_type_check CHECK (type IN ('WAITER', 'KITCHEN', 'TV', 'COURIER'));
