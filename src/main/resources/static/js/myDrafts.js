// My Drafts page: one table for every module the user may edit. The server decides which and the order.
$(function () {
	var TYPES = {
		SO: {
			label: "SO", url: api.SO_DRAFT,
			open: function (d) {
				return (d.refId ? "edit_salesOrder/" + encodeURIComponent(d.refId) : "new_salesOrder") + "?draftId=" + d.id;
			}
		},
		PO: {
			label: "PO", url: api.PO_DRAFT,
			open: function (d) {
				return (d.refId ? "purchase/view?poNumber=" + encodeURIComponent(d.refId) + "&" : "purchaseOrder?") + "draftId=" + d.id;
			}
		},
		GRN: { label: "GRN", url: api.GRN_DRAFT, open: function (d) { return "new_grn?draftId=" + d.id; } },
		DC: { label: "DC", url: api.DC_DRAFT, open: function (d) { return "deliveryChallan?draftId=" + d.id; } }
	};

	var deleted = false;
	var request = 0; // replies to an earlier load are ignored

	function fail(xhr) {
		$.error(xhr.status === 404 ? xhr.responseText : "Draft request failed (" + xhr.status + ")");
	}

	// dd-mm-yyyy, like the rest of the application
	function when(ms) {
		var d = new Date(ms);
		function two(n) { return (n < 10 ? "0" : "") + n; }
		return two(d.getDate()) + "-" + two(d.getMonth() + 1) + "-" + d.getFullYear()
			+ " " + two(d.getHours()) + ":" + two(d.getMinutes());
	}

	function row(d) {
		var type = TYPES[d.type];
		function post(action) {
			$.ajax({ type: "POST", url: type.url + "/" + d.id + "/" + action, error: fail, success: load });
		}
		var $actions = $('<td class="text-right text-nowrap">');
		if (deleted) {
			$('<button type="button" class="btn btn-outline-secondary btn-sm">Restore</button>')
				.on("click", function () { post("restore"); }).appendTo($actions);
		} else {
			$('<a class="btn btn-primary btn-sm mr-2">Open</a>').attr("href", type.open(d)).appendTo($actions);
			$('<button type="button" class="btn btn-outline-danger btn-sm">Delete</button>').on("click", function () {
				if (window.confirm("Delete this draft?")) { post("delete"); }
			}).appendTo($actions);
		}
		// .text() keeps a typed PO number from being read as HTML
		var $reference = $("<td>").text(d.title);
		if (!d.refId) { $reference.append($('<span class="badge badge-secondary ml-2">').text(type.label + " not created yet")); }
		return $("<tr>")
			.append($("<td>").text(type.label))
			.append($reference)
			.append($("<td>").text(when(d.updated)))
			.append($actions);
	}

	// one call for all modules, newest first
	function load() {
		var mine = ++request;
		var $body = $("#draftRows").empty();
		$("#draftCount").text("");
		$.ajax({ url: api.DRAFTS + "?deleted=" + deleted, cache: false, error: fail, success: function (drafts) {
			if (mine !== request) { return; }
			if (!$.isArray(drafts)) { $.error("Log in again to see your drafts"); return; }
			$("#draftCount").text(drafts.length + (drafts.length === 1 ? " draft" : " drafts"));
			$.each(drafts, function (i, d) { $body.append(row(d)); });
			if (!drafts.length) {
				var $none = $('<td colspan="4" class="text-center text-muted">').text(deleted ? "No deleted drafts" : "No drafts yet");
				$body.append($("<tr>").append($none));
			}
		} });
	}

	$(".draftView").on("click", function () {
		deleted = $(this).data("deleted") === true;
		$(".draftView").removeClass("btn-primary").addClass("btn-outline-primary").attr("aria-pressed", "false");
		$(this).removeClass("btn-outline-primary").addClass("btn-primary").attr("aria-pressed", "true");
		load();
	});
	load();
});
