<%@ page language="java" contentType="text/html; charset=ISO-8859-1"
	pageEncoding="ISO-8859-1"%>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core"%>
<%@ taglib uri="http://tiles.apache.org/tags-tiles" prefix="tiles"%>
<!DOCTYPE html>
<html>
<head>
<meta charset="ISO-8859-1">
<title><tiles:insertAttribute name="title" /></title>
<tiles:insertAttribute name="header-resources" />
<script src="<c:url value="/resources/js/myDrafts.js?v=20261126-one-call" />"></script>
<style>
	#draftTable { table-layout: fixed; min-width: 640px; font-size: 14px; }
	/* common.css removes the top padding of every table cell; put it back here */
	#draftTable > thead > tr > th, #draftTable > tbody > tr > td {
		padding: .65rem 1rem !important;
		vertical-align: middle;
	}
	#draftTable > thead > tr > th { border-top: 0; background: #f4f6f9; white-space: nowrap; }
	#draftTable td { word-wrap: break-word; }
	#draftTable .btn { min-width: 76px; }
</style>
</head>
<body class="hold-transition sidebar-mini layout-fixed">
	<div class="wrapper">
		<tiles:insertAttribute name="header" />
		<tiles:insertAttribute name="sideMenu" />

		<div class="content-wrapper">
			<div class="container-fluid pt-3">
				<div class="card">
					<div class="card-header d-flex align-items-center flex-wrap px-3">
						<div class="btn-group btn-group-sm" role="group" aria-label="Which drafts to show">
							<button type="button" class="btn btn-primary draftView" data-deleted="false" aria-pressed="true">Drafts</button>
							<button type="button" class="btn btn-outline-primary draftView" data-deleted="true" aria-pressed="false">Deleted</button>
						</div>
						<span id="draftCount" class="text-muted small ml-auto" role="status"></span>
					</div>
					<div class="card-body p-0 table-responsive">
						<table id="draftTable" class="table table-hover mb-0">
							<colgroup>
								<col style="width: 11%">
								<col>
								<col style="width: 18%">
								<col style="width: 200px">
							</colgroup>
							<thead>
								<tr>
									<th>Module</th>
									<th>Reference</th>
									<th>Last saved</th>
									<th class="text-right">Action</th>
								</tr>
							</thead>
							<tbody id="draftRows"></tbody>
						</table>
					</div>
				</div>
			</div>
		</div>
		<tiles:insertAttribute name="footer" />
	</div>
</body>
</html>
