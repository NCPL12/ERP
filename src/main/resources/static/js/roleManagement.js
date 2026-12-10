var roles = [];
var selectedRoleId = null;
var currentGrid = [];
var currentTiles = [];
var currentReports = [];   // NEW

$(document).ready(function () {
	loadRoles();

	$("#newRoleBtn").on("click", function () {
		$("#newRoleName").val("");
		$("#newRoleModal").modal("show");
	});

	$("#createRoleBtn").on("click", createRole);
	$("#savePermissionsBtn").on("click", savePermissions);
});

function loadRoles() {
	$.ajax({
		url: api.ROLE_API,
		type: "GET",
		success: function (response) {
			roles = response;
			renderRoleList();
			if (!selectedRoleId && roles.length > 0) {
				selectRole(roles[0].roleId);
			}
		},
		error: function (xhr) {
			alert("Unable to load roles. Status: " + xhr.status);
		}
	});
}

function escapeHtml(text) {
	if (text === null || text === undefined) {
		return "";
	}
	var div = document.createElement("div");
	div.textContent = String(text);
	return div.innerHTML;
}

function renderRoleList() {
	var html = "";
	$.each(roles, function (i, role) {
		var activeClass = (String(role.roleId) === String(selectedRoleId)) ? "active" : "";
		var roleId = String(role.roleId);
		var roleNameEsc = escapeHtml(role.name);
		var userCountEsc = escapeHtml(role.userCount);
		html += '<a href="#" class="role-row ' + activeClass + '" data-role-id="' + roleId + '">' +
			'<span>' + roleNameEsc + '</span>' +
			'<span class="role-row-right">' +
			'<span class="role-count" title="users with this role">' + userCountEsc + '</span>' +
			'<i class="fa fa-trash role-delete-btn" data-role-id="' + roleId + '" data-role-name="' + roleNameEsc + '" title="Delete role"></i>' +
			'</span>' +
			'</a>';
	});
	$("#roleList").html(html);

	$(".role-row").on("click", function (e) {
		e.preventDefault();
		selectRole($(this).data("role-id"));
	});

	$(".role-delete-btn").on("click", function (e) {
		e.preventDefault();
		e.stopPropagation();
		deleteRole($(this).data("role-id"), $(this).text() || $(this).attr("data-role-name"));
	});
}

function deleteRole(roleId, roleName) {
	if (!confirm("Delete role '" + roleName + "'? This cannot be undone.")) {
		return;
	}
	$.ajax({
		url: api.ROLE_API + "/" + roleId,
		type: "DELETE",
		success: function () {
			if (String(selectedRoleId) === String(roleId)) {
				selectedRoleId = null;
			}
			loadRoles();
		},
		error: function (xhr) {
			if (xhr.status === 409) {
				alert(xhr.responseText);
			} else {
				alert("Unable to delete role. Status: " + xhr.status);
			}
		}
	});
}

// "Edit SO quantity on locked items" flag for the selected role, saved immediately on change.
var amdMailUsersLoaded = false;

function loadSalesQtyFlag(roleId) {
	$("#salesQtyFlagRow").show();
	// Options must exist before .val() is applied, so load the user list first, then the role's setting.
	var usersReady = amdMailUsersLoaded ? $.Deferred().resolve() : $.ajax({
		url: api.ROLE_API + "/mail-users",
		type: "GET"
	}).done(function (users) {
		var opts = '<option value="">-- none --</option>';
		$.each(users, function (i, u) {
			opts += '<option value="' + escapeHtml(u.username) + '">' + escapeHtml(u.label) + '</option>';
		});
		$("#amdMailUser, #designMailUser").html(opts);
		amdMailUsersLoaded = true;
	});
	usersReady.always(function () { loadSalesQtyFlagValues(roleId); });
}

function loadSalesQtyFlagValues(roleId) {
	$.ajax({
		url: api.ROLE_API + "/" + roleId + "/sales-qty-edit",
		type: "GET",
		success: function (resp) {
			$("#salesQtyEditFlag").prop("checked", !!resp.enabled);
			$("#amdMailUser").val(resp.mailUsername || "");
			$("#designMailUser").val(resp.designMailUsername || "");
		},
		error: function (xhr) {
			alert("Unable to load sales quantity setting. Status: " + xhr.status);
		}
	});
}

// Saves both the checkbox and the mail recipient for the selected role.
function saveSalesQtyFlag(previousEnabled) {
	$.ajax({
		url: api.ROLE_API + "/" + selectedRoleId + "/sales-qty-edit",
		type: "PUT",
		data: {
			enabled: $("#salesQtyEditFlag").is(":checked"),
			mailUsername: $("#amdMailUser").val() || "",
			designMailUsername: $("#designMailUser").val() || ""
		},
		success: function () {
			if ($.success) { $.success("Sales quantity setting saved"); }
		},
		error: function (xhr) {
			$("#salesQtyEditFlag").prop("checked", previousEnabled);
			alert(xhr.responseText || ("Save failed. Status: " + xhr.status));
		}
	});
}

$(document).on("change", "#salesQtyEditFlag", function () {
	saveSalesQtyFlag(!$(this).is(":checked"));
});
$(document).on("change", "#amdMailUser, #designMailUser", function () {
	saveSalesQtyFlag($("#salesQtyEditFlag").is(":checked"));
});

// "Configure" popup: amount-discrepancy mail on/off + which users get it, for the selected role.
$(document).on("click", "#discrepancyConfigBtn", function () {
	var roleId = selectedRoleId;
	if (!roleId) { alert("Select a role first."); return; }
	$.when(
		$.ajax({ url: api.ROLE_API + "/mail-users", type: "GET" }),
		$.ajax({ url: api.ROLE_API + "/" + roleId + "/discrepancy-mail", type: "GET" })
	).done(function (usersRes, cfgRes) {
		var chosen = cfgRes[0].usernames || [];
		var opts = "";
		$.each(usersRes[0], function (i, u) {
			opts += '<option value="' + escapeHtml(u.username) + '"' + ($.inArray(u.username, chosen) >= 0 ? " selected" : "") + ">" + escapeHtml(u.label) + "</option>";
		});
		$("#discrepancyMailUsers").html(opts);
		$("#discrepancyEnabled").prop("checked", !!cfgRes[0].enabled);
		$("#discrepancyMailBox").toggle(!!cfgRes[0].enabled);
		$("#discrepancyModal").modal("show");
	}).fail(function (xhr) {
		alert("Unable to load discrepancy mail setting. Status: " + xhr.status);
	});
});

$(document).on("change", "#discrepancyEnabled", function () {
	$("#discrepancyMailBox").toggle($(this).is(":checked"));
});

$(document).on("click", "#discrepancySaveBtn", function () {
	$.ajax({
		url: api.ROLE_API + "/" + selectedRoleId + "/discrepancy-mail",
		type: "PUT",
		traditional: true,
		data: { enabled: $("#discrepancyEnabled").is(":checked"), usernames: $("#discrepancyMailUsers").val() || [] },
		success: function () {
			$("#discrepancyModal").modal("hide");
			if ($.success) { $.success("Discrepancy mail setting saved"); }
		},
		error: function (xhr) {
			alert(xhr.responseText || ("Save failed. Status: " + xhr.status));
		}
	});
});

function selectRole(roleId) {
	loadSalesQtyFlag(roleId);
	selectedRoleId = roleId;
	renderRoleList();
	var hasEdit = window && window.hasUserManagementEdit ? window.hasUserManagementEdit : false;
	$("#savePermissionsBtn").prop("disabled", !hasEdit);
	$("#newRoleBtn").prop("disabled", !hasEdit);

	var currentRid = selectedRoleId;
	currentGrid = [];
	currentTiles = [];
	currentReports = [];   // NEW

	$.when(
		$.ajax({
			url: api.ROLE_API + "/" + roleId + "/permissions",
			type: "GET",
			cache: false
		}),
		$.ajax({
			url: api.ROLE_API + "/" + roleId + "/dashboard-tiles",
			type: "GET",
			cache: false
		}),
		$.ajax({   // NEW
			url: api.ROLE_API + "/" + roleId + "/report-items",
			type: "GET",
			cache: false
		})
	).done(function (permResp, tilesResp, reportsResp) {
		if (String(currentRid) !== String(selectedRoleId)) {
			return;
		}
		currentGrid = permResp[0];
		currentTiles = tilesResp[0];
		currentReports = reportsResp[0];   // NEW
		renderGrid();
		updateRoleSummary();
	}).fail(function (xhr) {
		if (xhr && xhr.status) {
			alert("Unable to load role details. Status: " + xhr.status);
		} else {
			alert("Unable to load role details.");
		}
	});
}

function updateRoleSummary() {
	var role = roles.find(function (r) { return String(r.roleId) === String(selectedRoleId); });
	var viewable = currentGrid.filter(function (row) { return row.canView; }).length;
	if (!role) {
		$("#roleSummary").text("Select a role");
		return;
	}
	$("#roleSummary").text(role.name + " · " + viewable + " of " + currentGrid.length + " modules · " +
		role.userCount + " user" + (role.userCount === 1 ? "" : "s") + " hold this role");
}

function renderGrid() {
	var rows = "";
	$.each(currentGrid, function (i, row) {
		var url = row.url || "";
		rows += '<tr data-module="' + row.module + '" data-editable="' + row.editable + '" data-deletable="' + row.deletable + '">' +
			'<td><span class="ra-module-name">' + row.label + '</span><span class="ra-module-url">' + url + '</span></td>' +
			'<td><input type="checkbox" class="view-box" ' + (row.canView ? "checked" : "") + '></td>' +
			editDeleteCell("edit-box", row.canView && row.editable, row.canEdit) +
			editDeleteCell("delete-box", row.canView && row.deletable, row.canDelete) +
			'</tr>';
	});
	$("#permissionGridBody").html(rows);
	renderDashboardTilesRow();
	renderReportsRow();   // NEW
}

// No View, or the module has no such permission at all (e.g. DASHBOARD has no
// Edit/Delete) -> show a dash instead of a dead/meaningless checkbox.
function editDeleteCell(cssClass, applicable, checked) {
	if (!applicable) {
		return '<td class="ra-not-applicable">&ndash;</td>';
	}
	return '<td><input type="checkbox" class="' + cssClass + '" ' + (checked ? "checked" : "") + '></td>';
}

// Which of the 7 /dashboard tiles this role sees — only shown while the
// DASHBOARD module's View box is ticked.
function renderDashboardTilesRow() {
	$("#permissionGridBody .dashboard-tiles-row").remove();
	var dashViewOn = $('#permissionGridBody tr[data-module="DASHBOARD"] .view-box').is(":checked");
	if (!dashViewOn || currentTiles.length === 0) {
		return;
	}
	var boxes = "";
	$.each(currentTiles, function (i, tile) {
		var key = tile && tile.key ? escapeHtml(tile.key) : "";
		var label = tile && tile.label ? escapeHtml(tile.label) : key;
		boxes += '<label class="ra-tile-check"><input type="checkbox" class="tile-box" data-tile="' + key + '" ' +
			(tile.visible ? "checked" : "") + '>&nbsp;' + label + '</label>';
	});
	var row = '<tr class="dashboard-tiles-row"><td colspan="4"><div class="ra-tiles-inline">' +
		'<span class="ra-tiles-label">Dashboard tiles</span>' +
		'<div class="ra-tiles-checks">' + boxes + '</div></div></td></tr>';
	$('#permissionGridBody tr[data-module="DASHBOARD"]').after(row);
}

// NEW: which reports this role can open — only shown while the
// REPORTS module's View box is ticked.
function renderReportsRow() {
	$("#permissionGridBody .reports-items-row").remove();
	var viewOn = $('#permissionGridBody tr[data-module="REPORTS"] .view-box').is(":checked");
	if (!viewOn || currentReports.length === 0) {
		return;
	}
	var boxes = "";
	$.each(currentReports, function (i, rep) {
		var key = rep && rep.key ? escapeHtml(rep.key) : "";
		var label = rep && rep.label ? escapeHtml(rep.label) : key;
		boxes += '<label class="ra-tile-check"><input type="checkbox" class="report-box" data-report="' + key + '" ' +
			(rep.visible ? "checked" : "") + '>&nbsp;' + label + '</label>';
	});
	var row = '<tr class="reports-items-row"><td colspan="4"><div class="ra-tiles-inline">' +
		'<span class="ra-tiles-label">Report items</span>' +
		'<div class="ra-tiles-checks">' + boxes + '</div></div></td></tr>';
	$('#permissionGridBody tr[data-module="REPORTS"]').after(row);
}

$(document).on("change", "#permissionGridBody .report-box", function () {
	var key = $(this).data("report");
	var visible = $(this).is(":checked");
	$.each(currentReports, function (i, report) {
		if (report.key === key) report.visible = visible;
	});
});

// Ticking Edit or Delete switches View on and locks it.
$(document).on("change", "#permissionGridBody .edit-box, #permissionGridBody .delete-box", function () {
	var row = $(this).closest("tr");
	if ($(this).is(":checked")) {
		row.find(".view-box").prop("checked", true);
	}
	var stillForced = row.find(".edit-box:checked, .delete-box:checked").length > 0;
	row.find(".view-box").prop("disabled", stillForced);
});
$(document).on("change", "#permissionGridBody .view-box", function () {
	var row = $(this).closest("tr");
	var checked = $(this).is(":checked");
	if (checked) {
		// Was showing dashes — turn them into real boxes,
		// unless the module doesn't support that permission at all (e.g. DASHBOARD).
		var editable = row.data("editable") === true || row.data("editable") === "true";
		var deletable = row.data("deletable") === true || row.data("deletable") === "true";
		row.find("td.ra-not-applicable").each(function () {
			var $td = $(this);
			var isEditCol = $td.index() === 2;
			if (isEditCol ? !editable : !deletable) {
				return;
			}
			$td.removeClass("ra-not-applicable").html('<input type="checkbox" class="' + (isEditCol ? "edit-box" : "delete-box") + '">');
		});
		var stillForced = row.find(".edit-box:checked, .delete-box:checked").length > 0;
		row.find(".view-box").prop("disabled", stillForced);
	} else {
		// No View => Edit/Delete are meaningless again — collapse back to dashes, preserving visual state by clearing checks
		row.find(".edit-box, .delete-box").prop("checked", false);
		row.find(".edit-box, .delete-box").closest("td").addClass("ra-not-applicable").html("&ndash;");
		row.find(".view-box").prop("disabled", false);
	}
	if (row.data("module") === "DASHBOARD") {
		renderDashboardTilesRow();
	}
	if (row.data("module") === "REPORTS") {   // NEW
		renderReportsRow();
	}
});

function createRole() {
	var name = $("#newRoleName").val().trim();
	if (!name) {
		alert("Role name is required.");
		return;
	}

	$.ajax({
		url: api.ROLE_API + "?name=" + encodeURIComponent(name),
		type: "POST",
		success: function (response) {
			$("#newRoleModal").modal("hide");
			loadRoles();
		},
		error: function (xhr) {
			if (xhr.status === 409) {
				alert(xhr.responseText);
			} else {
				alert("Unable to create role. Status: " + xhr.status);
			}
		}
	});
}

function savePermissions() {
	if (!selectedRoleId) {
		return;
	}

	var rows = [];
	$("#permissionGridBody tr[data-module]").each(function () {
		var tr = $(this);
		var module = tr.data("module");
		if (!module) {
			return;
		}
		rows.push({
			module: module,
			canView: tr.find(".view-box").is(":checked"),
			canEdit: tr.find(".edit-box").is(":checked"),
			canDelete: tr.find(".delete-box").is(":checked")
		});
	});

	var tileKeys = [];
	$("#permissionGridBody .tile-box:checked").each(function () {
		var t = $(this).data("tile");
		if (t) {
			tileKeys.push(String(t));
		}
	});

	if ($("#permissionGridBody .dashboard-tiles-row").length && tileKeys.length === 0) {
		alert("At least one dashboard tile must be enabled.");
		return;
	}

	// NEW
	var reportKeys = [];
	$("#permissionGridBody .report-box:checked").each(function () {
		var t = $(this).data("report");
		if (t) {
			reportKeys.push(String(t));
		}
	});

	// Keep the selection when Reports view is temporarily switched off.
	if (!$("#permissionGridBody .reports-items-row").length) {
		reportKeys = currentReports.filter(function (report) { return report.visible; })
			.map(function (report) { return report.key; });
	}

	if ($("#permissionGridBody .reports-items-row").length && reportKeys.length === 0) {
		alert("At least one report must be enabled.");
		return;
	}

	$.ajax({
		url: api.ROLE_API + "/" + selectedRoleId + "/permissions",
		type: "PUT",
		contentType: "application/json",
		data: JSON.stringify(rows),
		success: function () {
			$.ajax({
				url: api.ROLE_API + "/" + selectedRoleId + "/dashboard-tiles",
				type: "PUT",
				contentType: "application/json",
				data: JSON.stringify(tileKeys),
				success: function () {
					$.ajax({   // NEW
						url: api.ROLE_API + "/" + selectedRoleId + "/report-items",
						type: "PUT",
						contentType: "application/json",
						data: JSON.stringify(reportKeys),
						success: function () {
							alert("Permissions saved.");
							loadRoles();
							selectRole(selectedRoleId);
						},
						error: function (xhr) {
							alert(xhr.responseText || ("Permissions saved, but report items failed. Status: " + xhr.status));
						}
					});
				},
				error: function (xhr) {
					alert(xhr.responseText || ("Permissions saved, but dashboard tiles failed. Status: " + xhr.status));
				}
			});
		},
		error: function (xhr) {
			alert("Unable to save permissions. Status: " + xhr.status);
		}
	});
}
