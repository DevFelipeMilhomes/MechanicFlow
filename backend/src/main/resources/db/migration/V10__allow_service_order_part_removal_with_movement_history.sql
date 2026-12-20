ALTER TABLE stock_moviment
    DROP CONSTRAINT fk_stock_moviment_service_order_part;

ALTER TABLE stock_moviment
    ADD CONSTRAINT fk_stock_moviment_service_order_part
    FOREIGN KEY (service_order_part_id) REFERENCES service_order_part(id)
    ON UPDATE CASCADE ON DELETE SET NULL;
