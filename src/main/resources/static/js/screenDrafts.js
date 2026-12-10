// Drafts for the Purchase Order (new and edit), new GRN and new Delivery Challan screens. A draft is only JSON; no document is created.
// shortcut: Sales Order keeps its own copy of the save logic (salesOrderDraft.js), merge when either needs a change.
$(function () {
	var AUTO_SAVE_MS = 10000;

	function selectedText($select) {
		return $.trim($select.find("option:selected").text());
	}

	function options($select) {
		return $select.find("option").map(function () {
			return this.value ? [[this.value, $(this).text()]] : null;
		}).get();
	}

	// select a saved value, adding the option if the screen has not loaded it
	function choose($select, value, text) {
		if (value && !$select.find("option").filter(function () { return this.value === value; }).length) {
			$select.append(new Option(text || value, value));
		}
		$select.val(value).trigger("change.select2");
	}

	function hasOption($select, value) {
		return $select.find("option").filter(function () { return this.value === value; }).length > 0;
	}

	/* ---------- Purchase Order: new and edit ---------- */
	// the edit screen has delivery date and LR number; fields a screen does not have are simply not saved
	var PO_INPUTS = ["poDescription", "hsnCode", "qtyInput", "salesQtyInput", "unit", "upInput",
		"salesUnitPrice", "tax", "amtInput", "totalQty", "delivaryDate", "lrNum"];

	function readPoRow($row, data) {
		var $so = $row.find("select[id^=salesOrderDropdown]"), $desc = $row.find("select[id^=descriptionDropdown]"),
			$model = $row.find("select[id^=modelNo]");
		var row = { so: $so.val() || "", soText: selectedText($so), description: $desc.val() || "",
			descriptionText: selectedText($desc), model: $model.val() || "", modelText: selectedText($model),
			remQty: $row.find("input[id^=remQty]").val(), inputs: {} };
		PO_INPUTS.forEach(function (name) { row.inputs[name] = $row.find("input." + name).val(); });
		// option lists are stored once per sales order / item, however many rows share them
		if (row.so) { data.descriptions[row.so] = options($desc); }
		if (row.description) { data.models[row.description] = options($model); }
		return row;
	}

	function writeInputs($row, inputs) {
		PO_INPUTS.forEach(function (name) {
			if (inputs[name] !== undefined) { $row.find("input." + name).val(inputs[name]); }
		});
	}

	function writePoRow($row, row, data) {
		choose($row.find("select[id^=salesOrderDropdown]"), row.so, row.soText);
		[["select[id^=descriptionDropdown]", data.descriptions[row.so], row.description, row.descriptionText],
			["select[id^=modelNo]", data.models[row.description], row.model, row.modelText]].forEach(function (s) {
			var $select = $row.find(s[0]);
			(s[1] || []).forEach(function (o) {
				if (!hasOption($select, o[0])) { $select.append(new Option(o[1], o[0])); }
			});
			if (s[2]) { $select.prop("disabled", false); }
			choose($select, s[2], s[3]);
		});
		$row.find("input[id^=remQty]").val(row.remQty);
		writeInputs($row, row.inputs);
	}

	// runs once the requests started by the screen's own handlers have finished
	function whenIdle(then) {
		setTimeout(function () {
			if ($.active) { $(document).one("ajaxStop", then); } else { then(); }
		}, 0);
	}

	var purchaseOrder = {
		url: api.PO_DRAFT, form: "#purchaseOrderForm", button: "#savePurchaseOrder",
		collect: function () {
			var data = { vendor: $("#partyDropDown2").val() || "", total: $("#poTotal").val(), rows: [],
				descriptions: {}, models: {} };
			var used = !!data.vendor;
			$("#poTable > tbody > tr").each(function () {
				var row = readPoRow($(this), data);
				used = used || !!(row.so || row.inputs.poDescription || row.inputs.qtyInput);
				data.rows.push(row);
			});
			return used ? data : null;
		},
		title: function (data) {
			var vendor = data.vendor ? selectedText($("#partyDropDown2")) : "(no vendor)";
			return vendor + " / " + data.rows.length + " item row(s)";
		},
		fill: function (data, done) {
			var $vendor = $("#partyDropDown2");
			if (data.vendor && !hasOption($vendor, data.vendor)) {
				done("The vendor in this draft is no longer available.");
				return;
			}
			$vendor.val(data.vendor).trigger("change.select2");
			// the screen's own Add button builds the rows (it needs the vendor)
			for (var i = $("#poTable > tbody > tr").length; i < data.rows.length; i++) {
				$("#poTable .add").first().trigger("click");
			}
			whenIdle(function () {
				$("#poTable > tbody > tr").slice(data.rows.length).remove();
				$("#poTable > tbody > tr").each(function (r) {
					if (data.rows[r]) { writePoRow($(this), data.rows[r], data); }
				});
				$("#poTotal").val(data.total);
				done();
			});
		}
	};

	function itemId($row) {
		return $row.find("input[name$='.purchase_item_id']").val() || "";
	}

	function editRows() {
		return $("#poTableEdit > tbody > tr");
	}

	// the already-saved items of the order, by item id
	function savedItems() {
		var out = {};
		editRows().each(function () {
			var $row = $(this), values = {};
			if (!itemId($row)) { return; }
			PO_INPUTS.forEach(function (name) { values[name] = $row.find("input." + name).val(); });
			out[itemId($row)] = values;
		});
		return out;
	}

	var loadedItems = null; // the order as it was when this page opened

	var purchaseEdit = {
		url: api.PO_DRAFT, form: "#editPurchaseOrderForm", button: "#savePurchaseOrder",
		refId: function () { return $("#poNumEdit").val(); },
		collect: function () {
			loadedItems = loadedItems || savedItems();
			var data = { base: loadedItems, items: savedItems(), total: $("#poTotal").val(), rows: [],
				descriptions: {}, models: {} };
			editRows().each(function () {
				// the "no data" placeholder of an empty table is not a row
				if (!itemId($(this)) && $(this).find("input").length) { data.rows.push(readPoRow($(this), data)); }
			});
			return data;
		},
		title: function () {
			return $("#poNumEdit").val() + " / " + $.trim($("#vendorName").text()).replace(/^Vendor\s*:\s*/, "");
		},
		// saving an order replaces its items, so a draft only applies to the order exactly as it was
		fill: function (data, done) {
			var now = savedItems();
			var same = Object.keys(now).every(function (id) { return JSON.stringify(data.base[id]) === JSON.stringify(now[id]); })
				&& Object.keys(data.items).every(function (id) { return now.hasOwnProperty(id); });
			if (!same) {
				done("This purchase order changed after the draft was saved, so the draft was not applied.");
				return;
			}
			editRows().each(function () {
				var saved = data.items[itemId($(this))];
				if (saved) { writeInputs($(this), saved); }
			});
			data.rows.forEach(function () { $("#poTableEdit .add").first().trigger("click"); });
			// adding a row loads its dropdowns, which would clear values filled too early
			whenIdle(function () {
				var $added = editRows().filter(function () { return !itemId($(this)) && $(this).find("input").length; });
				data.rows.forEach(function (row, i) { writePoRow($added.eq(i), row, data); });
				$("#poTotal").val(data.total);
				done();
			});
		}
	};

	/* ---------- GRN and Delivery Challan: rows come from the server, a draft holds only what was typed ---------- */

	// apply saved values to the freshly loaded rows; a row whose quantities moved since the draft is left alone
	function applyRows(saved, $rows, read, write) {
		var current = {};
		$rows.each(function () { var row = read($(this)); current[row.id] = { $row: $(this), row: row }; });
		var skipped = 0;
		saved.forEach(function (item) {
			var now = current[item.id];
			if (!now || now.row.total !== item.total || now.row.done !== item.done) { skipped++; return; }
			write(now.$row, item);
		});
		return skipped ? skipped + " row(s) changed after the draft was saved, so their values were not applied." : null;
	}

	function readGrnRow($row) {
		return { id: $row.find("input.descriptionDropdown").val(), total: $.trim($row.children("td").eq(4).text()),
			done: $row.find("input[id^=remainingQty]").val(), qty: $row.find("input.receivedQty").val() };
	}

	var grn = {
		url: api.GRN_DRAFT, form: "#grnForm", button: "#saveGrn",
		collect: function () {
			var po = $("#purchaseOrderDropDown").val();
			if (!po) { return null; }
			return { po: po, invoiceDate: $("#invoiceDate").val(), invoiceNo: $("#invoiceNo").val(),
				items: $("#grnTable > tbody > tr").map(function () { return readGrnRow($(this)); }).get() };
		},
		title: function (data) {
			return data.po + " / Invoice " + (data.invoiceNo || "(not entered)");
		},
		fill: function (data, done) {
			var $po = $("#purchaseOrderDropDown");
			$("#invoiceDate").val(data.invoiceDate);
			$("#invoiceNo").val(data.invoiceNo);
			if (!hasOption($po, data.po)) {
				done("Purchase order " + data.po + " is no longer available for a GRN.");
				return;
			}
			$(document).one("ajaxStop", function () {
				done(applyRows(data.items, $("#grnTable > tbody > tr"), readGrnRow, function ($row, item) {
					$row.find("input.receivedQty").val(item.qty).trigger("keyup");
				}));
			});
			$po.val(data.po).trigger("change");
		}
	};

	function readDcRow($row) {
		return { id: $row.find("input.descriptionDropdown").val(), total: $row.find("input.dcTotalQty").val(),
			done: $row.find("input.dcDeliveredQty").val(), qty: $row.find("input.todaysQty").val(),
			design: $row.find("input.designArrData").val() };
	}

	var deliveryChallan = {
		url: api.DC_DRAFT, form: "#deliveryChallanForm", button: "#saveDeliveryChallan",
		collect: function () {
			var so = $("#clientPoDropdown").val();
			if (!so) { return null; }
			return { so: so, comment: $("#dcComment").val(),
				items: $("#dcTable > tbody > tr").map(function () { return readDcRow($(this)); }).get() };
		},
		title: function () {
			return selectedText($("#clientPoDropdown")) + " / " + ($.trim($("#clientName").text()) || "(client)");
		},
		fill: function (data, done) {
			var $so = $("#clientPoDropdown");
			$("#dcComment").val(data.comment);
			if (!hasOption($so, data.so)) {
				done("The client PO in this draft is no longer available for a delivery challan.");
				return;
			}
			$(document).one("ajaxStop", function () {
				var restored = [];
				var warning = applyRows(data.items, $("#dcTable > tbody > tr"), readDcRow, function ($row, item) {
					$row.find("input.todaysQty").val(item.qty);
					if (parseFloat(item.qty) > 0) { restored.push({ $row: $row, item: item }); }
				});
				if (!restored.length) { done(warning); return; }
				// loads available stock, which Save checks against; it also resets the design allocation
				$(document).one("ajaxStop", function () {
					restored.forEach(function (r) { r.$row.find("input.designArrData").val(r.item.design); });
					done(warning);
				});
				restored.forEach(function (r) { checkDesignItems(r.item.id, r.$row.index(), ""); });
			});
			$so.val(data.so).trigger("change");
		}
	};

	/* ---------- shared: buttons, save, auto-save, open ---------- */
	function setup(screen, drafts) {
		var refId = screen.refId ? screen.refId() : null; // set when editing an existing document
		var $form = $(screen.form);
		var $id = $('<input type="hidden" name="draftId">').appendTo($form);
		var $save = $('<button type="button" class="btn btn-secondary btn-sm btn-inline ml-1">Save as Draft</button>');
		var $status = $('<span class="text-muted small ml-2" role="status"></span>');
		$(screen.button).after($save, $status);

		var version = null, saving = false, stopped = false, filling = false;
		var lastSnapshot = JSON.stringify(screen.collect()); // an untouched screen is never saved

		function errorText(xhr) {
			return xhr.status === 404 || xhr.status === 409 ? xhr.responseText : "Draft request failed (" + xhr.status + ")";
		}

		function save(manual) {
			if (saving || filling) { return; }
			var data = screen.collect(), snapshot = JSON.stringify(data);
			if (!data) {
				if (manual) { $.error("Nothing to save yet"); }
				return;
			}
			// no auto-save while a popup is open
			if (!manual && (stopped || snapshot === lastSnapshot || $("body").hasClass("modal-open"))) { return; }
			saving = true;
			$.ajax({
				type: "POST", url: screen.url, global: false, contentType: "application/json",
				data: JSON.stringify({ id: $id.val() || null, version: version, refId: refId, title: screen.title(data), payload: snapshot }),
				success: function (r) {
					if (!r || !r.id) { $status.text("Draft NOT saved. Log in again."); return; }
					$id.val(r.id);
					version = r.version;
					lastSnapshot = snapshot;
					stopped = false;
					$status.text("Draft saved " + new Date().toLocaleTimeString());
					if (manual) { $.success("Draft saved"); }
				},
				error: function (xhr) {
					if (xhr.status === 404 || xhr.status === 409) { stopped = true; }
					$status.text("Draft NOT saved. " + errorText(xhr));
					if (manual) { $.error(errorText(xhr)); }
				},
				complete: function () { saving = false; }
			});
		}

		function open(id) {
			filling = true; // a half-filled screen must not be saved over the draft
			$.ajax({
				url: screen.url + "/" + id, cache: false, global: false,
				error: function (xhr) { filling = false; $.error(errorText(xhr)); },
				success: function (d) {
					if ((d.refId || null) !== refId) {
						filling = false;
						$.error("This draft belongs to a different document. Open it from My Drafts.");
						return;
					}
					screen.fill(JSON.parse(d.payload), function (warning) {
						filling = false;
						lastSnapshot = JSON.stringify(screen.collect());
						if (warning) {
							// leave the draft as it was; further typing is saved as a new one
							$.error(warning + " The draft is unchanged in My Drafts.");
							return;
						}
						$id.val(d.id);
						version = d.version;
					});
				}
			});
		}

		$save.on("click", function () { save(true); });
		// bound after the screen's own validation: once the document is on its way, stop saving drafts
		$(document).on("submit", screen.form, function (e) {
			if (!e.isDefaultPrevented()) { filling = true; }
		});

		setInterval(function () { save(false); }, AUTO_SAVE_MS);
		var asked = /[?&]draftId=(\d+)/.exec(window.location.search);
		if (asked) { open(asked[1]); return; }
		if (refId) { chooseDraft(drafts.filter(function (d) { return d.refId === refId; }), open); }
	}

	[purchaseOrder, purchaseEdit, grn, deliveryChallan].forEach(function (screen) {
		// a disabled Save button means this user cannot save here at all
		if (!$(screen.form).length || $(screen.button).prop("disabled")) { return; }
		// view mode of an existing GRN / DC
		if ((screen === grn && grnObj !== "") || (screen === deliveryChallan && dcObj !== "")) { return; }
		// users without draft access get an error here and no draft buttons
		$.ajax({ url: screen.url, cache: false, global: false, success: function (list) {
			if ($.isArray(list)) { setup(screen, list); }
		} });
	});
});
