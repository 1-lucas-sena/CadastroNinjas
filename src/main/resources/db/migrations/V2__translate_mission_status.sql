UPDATE tb_missoes
SET status = CASE status
                 WHEN 'DISPONIVEL' THEN 'AVAILABLE'
                 WHEN 'EM_ANDAMENTO' THEN 'IN_PROGRESS'
                 WHEN 'INATIVA' THEN 'INACTIVE'
                 WHEN 'CONCLUIDA' THEN 'COMPLETED'
                 ELSE status
    END
WHERE status IN (
                 'DISPONIVEL',
                 'EM_ANDAMENTO',
                 'INATIVA',
                 'CONCLUIDA'
    );