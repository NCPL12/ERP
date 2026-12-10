// Sales Order drafts (new orders and edits): the main screen is stored as JSON, never as a sales order.
// Cells are read by column position, so it does not depend on row ids.
$(function () {
	if (isAmendmentMode()) { return; } // read-only screen

	var AUTO_SAVE_MS = 10000;
	// column order of a row in #table-body
	var COLS = ["slNo", "description", "modelNo", "hsnCode", "servicehsnCode", "quantity",
		"amdQty", "unit", "unitPrice", "servicePrice", "amount"];
	// poDateVal replaces clientPoDate on the edit screen
	var HEADER = ["clientPoNumber", "clientPoDate", "poDateVal", "partyDropDown", "taxDropDown", "total", "gst", "grandTotal"];

	var soId = salesOrderObj == "" ? null : String(salesOrderObj.id);
	var draftVersion = null;
	var loaded;        // the order as it was when this page opened
	var lastSnapshot;  // what needs no saving, so an untouched screen never creates a draft
	var saving = false;
	var stopped = false;

	function cell($row, col) {
		return $row.children("td").eq(col).find("input,select").first();
	}

	function itemId($row) {
		return $row.find("input[id^=salesItemId]").val() || "";
	}

	function collect() {
		var data = { header: {}, items: [] };
		HEADER.forEach(function (id) { data.header[id] = $("#" + id).val(); });
		$("#table-body > tr").each(function () {
			var $row = $(this), item = { id: itemId($row) };
			COLS.forEach(function (name, i) { item[name] = cell($row, i).val(); });
			data.items.push(item);
		});
		return data;
	}

	// the already-saved item rows, by item id
	function savedRows(data) {
		var out = {};
		data.items.forEach(function (item) {
			if (item.id) { out[item.id] = JSON.stringify(COLS.map(function (name) { return item[name]; })); }
		});
		return out;
	}

	// An edit draft applies only if no saved item was added or altered since, and none it holds is gone.
	// An item missing only because it was deleted on that screen is fine.
	function unchanged(data) {
		var now = savedRows(loaded), base = data.base;
		return !!base && base.po === loaded.header.clientPoNumber
			&& Object.keys(now).every(function (id) { return base.rows[id] === now[id]; })
			&& data.items.every(function (item) { return !item.id || now.hasOwnProperty(item.id); });
	}

	function payload(data) {
		if (!soId) { return JSON.stringify(data); }
		var base = { po: loaded.header.clientPoNumber, rows: savedRows(loaded) };
		return JSON.stringify($.extend({ base: base }, data));
	}

	function fill(data) {
		var h = data.header;
		function set(id) { if (h[id] !== undefined) { $("#" + id).val(h[id]); } }
		// party first: its change handlers recalculate, and the saved values below must win
		["clientPoNumber", "clientPoDate", "poDateVal", "partyDropDown"].forEach(function (id) {
			if (h[id] !== undefined) { set(id); $("#" + id).trigger("change"); }
		});

		bulkLoading = true;
		data.items.forEach(function (item, i) {
			var $row;
			if (item.id) {
				$row = $("#table-body > tr").filter(function () { return itemId($(this)) === item.id; });
			} else {
				// a new order reuses its empty rows; an edit always adds one
				$row = soId ? $() : $("#table-body > tr").eq(i);
				if (!$row.length) { addSalesOrder(); $row = $("#table-body > tr").last(); }
			}
			var r = $row.index();
			COLS.forEach(function (name, c) { cell($row, c).val(item[name]); });
			applyAmdColumn(r);
			var $unit = cell($row, 7);
			// "Heading" rows need their read-only state back
			$unit.trigger($unit.find("option:selected").text() === "Heading" ? "change" : "change.select2");
		});
		bulkLoading = false;
		initUnitSelect2InChunks(0);

		["taxDropDown", "total", "gst", "grandTotal"].forEach(set);
	}

	function errorText(xhr) {
		return xhr.status === 404 || xhr.status === 409 ? xhr.responseText : "Draft request failed (" + xhr.status + ")";
	}

	function save(manual) {
		if (saving) { return; }
		var data = collect(), snapshot = JSON.stringify(data);
		// no auto-save while a popup is open: the order may be on its way to the server
		if (!manual && (stopped || snapshot === lastSnapshot || $("body").hasClass("modal-open"))) { return; }
		var po = data.header.clientPoNumber || "(no PO number)";
		var party = data.header.partyDropDown ? $("#partyDropDown option:selected").text() : "(no party)";
		saving = true;
		$.ajax({
			type: "POST",
			url: api.SO_DRAFT,
			global: false, // no page loader for a background save
			contentType: "application/json",
			data: JSON.stringify({
				id: $("#draftId").val() || null,
				version: draftVersion,
				refId: soId,
				title: (soId ? soId + " - " : "") + po + " / " + party,
				payload: payload(data)
			}),
			success: function (r) {
				// an expired session answers with the login page
				if (!r || !r.id) { $("#draftStatus").text("Draft NOT saved. Log in again."); return; }
				$("#draftId").val(r.id);
				draftVersion = r.version;
				lastSnapshot = snapshot;
				stopped = false;
				$("#draftStatus").text("Draft saved " + new Date().toLocaleTimeString());
				if (manual) { isDirty = false; $.success("Draft saved"); }
			},
			error: function (xhr) {
				// retrying cannot fix a draft that was deleted or changed elsewhere
				if (xhr.status === 404 || xhr.status === 409) { stopped = true; }
				$("#draftStatus").text("Draft NOT saved. " + errorText(xhr));
				if (manual) { $.error(errorText(xhr)); }
			},
			complete: function () { saving = false; }
		});
	}

	function openDraft(id) {
		$.ajax({
			url: api.SO_DRAFT + "/" + id, cache: false,
			error: function (xhr) { $.error(errorText(xhr)); },
			success: function (d) {
				var data = JSON.parse(d.payload);
				if ((d.refId || null) !== soId || (soId && !unchanged(data))) {
					$.error("This order changed after the draft was saved, so the draft was not applied. It is still in My Drafts.");
					return;
				}
				$("#draftId").val(d.id);
				draftVersion = d.version;
				fill(data);
				lastSnapshot = JSON.stringify(collect());
				isDirty = false;
			}
		});
	}

	function start(drafts) {
		if (!$.isArray(drafts)) { return; } // the session has expired
		loaded = collect();
		lastSnapshot = JSON.stringify(loaded);
		$("#saveDraft").show();
		if (role == "STORE") { $("#saveDraft").prop("disabled", true); return; }
		setInterval(function () { save(false); }, AUTO_SAVE_MS);

		var asked = /[?&]draftId=(\d+)/.exec(window.location.search);
		if (asked) { openDraft(asked[1]); return; }
		if (soId) { chooseDraft(drafts.filter(function (d) { return d.refId === soId; }), openDraft); }
	}

	$("#saveDraft").on("click", function () { save(true); });

	// Cancel clears the form; it must not then overwrite the draft with blanks
	$("#resetSalesOrder").on("click", function () {
		$("#draftId").val("");
		draftVersion = null;
		stopped = false;
		$("#draftStatus").text("");
		setTimeout(function () { lastSnapshot = JSON.stringify(collect()); }, 0);
	});

	// wait for the order rows and the AMDQTY permission; users without draft access get an error and no drafts
	$(document).one("ajaxStop", function () {
		$.ajax({ url: api.SO_DRAFT, cache: false, global: false, success: start });
	});
});
