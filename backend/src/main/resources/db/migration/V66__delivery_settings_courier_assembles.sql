-- O entregador monta a própria viagem pelo celular (RF47, etapa D3.3): opção do restaurante,
-- desligada por padrão. Desligada, quem monta é a equipe, no painel Delivery (D3.2).
ALTER TABLE delivery_settings ADD COLUMN courier_assembles BOOLEAN NOT NULL DEFAULT FALSE;
