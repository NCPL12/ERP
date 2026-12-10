-- Delivery Challan audit history, kept entirely in MySQL (no application change).
-- Run once. A trigger error blocks the DC save, so try it on a copy of the database first.
-- performed_by is known only for item rows: tbl_dc has no user column, and the app
-- connects as one database user.

CREATE TABLE tbl_dc_audit (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    dc_id            INT NULL,
    dc_item_id       INT NULL,          -- NULL for DC header rows
    action           VARCHAR(20) NOT NULL,
    performed_by     VARCHAR(255) NULL,
    action_performed TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    old_values       JSON NULL,
    new_values       JSON NULL,
    KEY idx_dc_audit_dc (dc_id)
);

CREATE TRIGGER trg_dc_audit_insert AFTER INSERT ON tbl_dc FOR EACH ROW
INSERT INTO tbl_dc_audit (dc_id, action, new_values)
VALUES (NEW.dc_id, 'CREATE', JSON_OBJECT('so_number', NEW.so_number, 'comment', NEW.dc_comment, 'archive', NEW.archive + 0));

CREATE TRIGGER trg_dc_audit_update AFTER UPDATE ON tbl_dc FOR EACH ROW
INSERT INTO tbl_dc_audit (dc_id, action, old_values, new_values)
SELECT NEW.dc_id,
       CASE WHEN OLD.archive <=> NEW.archive THEN 'UPDATE' WHEN NEW.archive + 0 = 1 THEN 'ARCHIVE' ELSE 'UNARCHIVE' END,
       JSON_OBJECT('so_number', OLD.so_number, 'comment', OLD.dc_comment, 'archive', OLD.archive + 0),
       JSON_OBJECT('so_number', NEW.so_number, 'comment', NEW.dc_comment, 'archive', NEW.archive + 0)
FROM DUAL
WHERE NOT (OLD.so_number <=> NEW.so_number AND OLD.dc_comment <=> NEW.dc_comment AND OLD.archive <=> NEW.archive);

CREATE TRIGGER trg_dc_audit_delete AFTER DELETE ON tbl_dc FOR EACH ROW
INSERT INTO tbl_dc_audit (dc_id, action, old_values)
VALUES (OLD.dc_id, 'DELETE', JSON_OBJECT('so_number', OLD.so_number, 'comment', OLD.dc_comment, 'archive', OLD.archive + 0));

CREATE TRIGGER trg_dc_item_audit_insert AFTER INSERT ON tbl_dc_items FOR EACH ROW
INSERT INTO tbl_dc_audit (dc_id, dc_item_id, action, performed_by, new_values)
VALUES (NEW.dc_id, NEW.dc_item_id, 'CREATE', NEW.created_by,
        JSON_OBJECT('sales_item_id', NEW.description, 'sl_no', NEW.sl_no, 'model', NEW.so_model_no,
                    'total_qty', NEW.total_quantity, 'delivered_qty', NEW.delivered_quantity, 'todays_qty', NEW.todays_qty));

CREATE TRIGGER trg_dc_item_audit_update AFTER UPDATE ON tbl_dc_items FOR EACH ROW
INSERT INTO tbl_dc_audit (dc_id, dc_item_id, action, performed_by, old_values, new_values)
SELECT NEW.dc_id, NEW.dc_item_id, 'UPDATE', NEW.last_modified_by,
       JSON_OBJECT('dc_id', OLD.dc_id, 'sales_item_id', OLD.description, 'sl_no', OLD.sl_no, 'model', OLD.so_model_no,
                   'total_qty', OLD.total_quantity, 'delivered_qty', OLD.delivered_quantity, 'todays_qty', OLD.todays_qty),
       JSON_OBJECT('dc_id', NEW.dc_id, 'sales_item_id', NEW.description, 'sl_no', NEW.sl_no, 'model', NEW.so_model_no,
                   'total_qty', NEW.total_quantity, 'delivered_qty', NEW.delivered_quantity, 'todays_qty', NEW.todays_qty)
FROM DUAL
WHERE NOT (OLD.dc_id <=> NEW.dc_id AND OLD.description <=> NEW.description AND OLD.sl_no <=> NEW.sl_no
           AND OLD.so_model_no <=> NEW.so_model_no AND OLD.total_quantity <=> NEW.total_quantity
           AND OLD.delivered_quantity <=> NEW.delivered_quantity AND OLD.todays_qty <=> NEW.todays_qty);

-- On delete the row carries no deleter, so performed_by stays NULL.
CREATE TRIGGER trg_dc_item_audit_delete AFTER DELETE ON tbl_dc_items FOR EACH ROW
INSERT INTO tbl_dc_audit (dc_id, dc_item_id, action, old_values)
VALUES (OLD.dc_id, OLD.dc_item_id, 'DELETE',
        JSON_OBJECT('sales_item_id', OLD.description, 'sl_no', OLD.sl_no, 'model', OLD.so_model_no,
                    'total_qty', OLD.total_quantity, 'delivered_qty', OLD.delivered_quantity, 'todays_qty', OLD.todays_qty));

-- View history of one DC:
-- SELECT * FROM tbl_dc_audit WHERE dc_id = ? ORDER BY id;
