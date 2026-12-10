-- GRN audit history, kept entirely in MySQL (no application change).
-- Run once. A trigger error blocks the GRN save, so try it on a copy of the database first.
-- performed_by comes from created_by/last_modified_by; a delete row carries no deleter.
-- Item rows link through tbl_grn_items.grn_id (the column the application maps).

CREATE TABLE tbl_grn_audit (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    grn_id           VARCHAR(255) NULL,
    grn_item_id      INT NULL,          -- NULL for GRN header rows
    action           VARCHAR(20) NOT NULL,
    performed_by     VARCHAR(255) NULL,
    action_performed TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    old_values       JSON NULL,
    new_values       JSON NULL,
    KEY idx_grn_audit_grn (grn_id)
);

CREATE TRIGGER trg_grn_audit_insert AFTER INSERT ON tbl_grn FOR EACH ROW
INSERT INTO tbl_grn_audit (grn_id, action, performed_by, new_values)
VALUES (NEW.grn_id, 'CREATE', NEW.created_by,
        JSON_OBJECT('po_number', NEW.po_number, 'invoice_no', NEW.invoice_no, 'invoice_date', NEW.invoice_date,
                    'qty_received', NEW.quantity_received, 'archive', NEW.archive));

CREATE TRIGGER trg_grn_audit_update AFTER UPDATE ON tbl_grn FOR EACH ROW
INSERT INTO tbl_grn_audit (grn_id, action, performed_by, old_values, new_values)
SELECT NEW.grn_id,
       CASE WHEN OLD.archive <=> NEW.archive THEN 'UPDATE' WHEN NEW.archive = 1 THEN 'ARCHIVE' ELSE 'UNARCHIVE' END,
       NEW.last_modified_by,
       JSON_OBJECT('po_number', OLD.po_number, 'invoice_no', OLD.invoice_no, 'invoice_date', OLD.invoice_date,
                   'qty_received', OLD.quantity_received, 'archive', OLD.archive),
       JSON_OBJECT('po_number', NEW.po_number, 'invoice_no', NEW.invoice_no, 'invoice_date', NEW.invoice_date,
                   'qty_received', NEW.quantity_received, 'archive', NEW.archive)
FROM DUAL
WHERE NOT (OLD.po_number <=> NEW.po_number AND OLD.invoice_no <=> NEW.invoice_no AND OLD.invoice_date <=> NEW.invoice_date
           AND OLD.quantity_received <=> NEW.quantity_received AND OLD.archive <=> NEW.archive);

CREATE TRIGGER trg_grn_audit_delete AFTER DELETE ON tbl_grn FOR EACH ROW
INSERT INTO tbl_grn_audit (grn_id, action, old_values)
VALUES (OLD.grn_id, 'DELETE',
        JSON_OBJECT('po_number', OLD.po_number, 'invoice_no', OLD.invoice_no, 'invoice_date', OLD.invoice_date,
                    'qty_received', OLD.quantity_received, 'archive', OLD.archive));

CREATE TRIGGER trg_grn_item_audit_insert AFTER INSERT ON tbl_grn_items FOR EACH ROW
INSERT INTO tbl_grn_audit (grn_id, grn_item_id, action, performed_by, new_values)
VALUES (NEW.grn_id, NEW.grn_item_id, 'CREATE', NEW.created_by,
        JSON_OBJECT('po_item_id', NEW.po_item_id, 'received_qty', NEW.received_quantity,
                    'unit_price', NEW.unit_price, 'amount', NEW.amount));

CREATE TRIGGER trg_grn_item_audit_update AFTER UPDATE ON tbl_grn_items FOR EACH ROW
INSERT INTO tbl_grn_audit (grn_id, grn_item_id, action, performed_by, old_values, new_values)
SELECT NEW.grn_id, NEW.grn_item_id, 'UPDATE', NEW.last_modified_by,
       JSON_OBJECT('grn_id', OLD.grn_id, 'po_item_id', OLD.po_item_id, 'received_qty', OLD.received_quantity,
                   'unit_price', OLD.unit_price, 'amount', OLD.amount),
       JSON_OBJECT('grn_id', NEW.grn_id, 'po_item_id', NEW.po_item_id, 'received_qty', NEW.received_quantity,
                   'unit_price', NEW.unit_price, 'amount', NEW.amount)
FROM DUAL
WHERE NOT (OLD.grn_id <=> NEW.grn_id AND OLD.po_item_id <=> NEW.po_item_id
           AND OLD.received_quantity <=> NEW.received_quantity AND OLD.unit_price <=> NEW.unit_price
           AND OLD.amount <=> NEW.amount);

CREATE TRIGGER trg_grn_item_audit_delete AFTER DELETE ON tbl_grn_items FOR EACH ROW
INSERT INTO tbl_grn_audit (grn_id, grn_item_id, action, old_values)
VALUES (OLD.grn_id, OLD.grn_item_id, 'DELETE',
        JSON_OBJECT('po_item_id', OLD.po_item_id, 'received_qty', OLD.received_quantity,
                    'unit_price', OLD.unit_price, 'amount', OLD.amount));

-- View history of one GRN:
-- SELECT * FROM tbl_grn_audit WHERE grn_id = ? ORDER BY id;
