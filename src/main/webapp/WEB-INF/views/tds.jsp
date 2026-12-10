<%@ page language="java" contentType="text/html; charset=ISO-8859-1"
	pageEncoding="ISO-8859-1"%>

<%@ taglib prefix="spring" uri="http://www.springframework.org/tags"%>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core"%>
<%@ taglib prefix="form" uri="http://www.springframework.org/tags/form"%>
<%@ taglib uri="http://tiles.apache.org/tags-tiles" prefix="tiles"%>


<c:url var="ROOT" value="/"></c:url>
<c:url var="RESOURCES" value="/resources/"></c:url>
<%
response.setHeader("Cache-Control", "no-cache, no-store, must-revalidate"); // HTTP 1.1.
response.setHeader("Pragma", "no-cache"); // HTTP 1.0.
%>
<!DOCTYPE html>
<html>

<head>
<meta charset="ISO-8859-1">
<title><tiles:insertAttribute name="title" /></title>
<tiles:insertAttribute name="header-resources" />



<link rel="stylesheet" href="resources/css/salesOrder.css">
<script src="<c:url value="/resources/js/tds.js" />"></script>
<script src="${RESOURCES}js/common.js"></script>

<script type="text/javascript">
var customerPartyList =${customerPartyList};
var itemList=${itemList};
var unitsList=${unitsList};
var salesOrderList=${salesOrderList};
var obj = '${salesOrderObj}';
obj = obj.replace(/\&/g, "\'");
obj = obj.replace(/\&/g, "\"");
 var salesOrderObj = "";
 if ('${salesOrderObj}' != null && '${salesOrderObj}' != "") {
	 salesOrderObj= $.parseJSON(obj);
 }
  var userName=${userName};
 var errorMessage = '${errorMessage}';
 if (errorMessage && errorMessage != '') {
	 alert("Error: " + errorMessage);
 }



</script>
<style type="text/css">
.lbl-biiling-popup{
	font-weight: 700;
}
/* .ui-autocomplete {
    max-height: 500px;
    overflow-y: auto;
    overflow-x: hidden;
    padding-right: 20px;
}

* html .ui-autocomplete {
    height: 100px;
} */

/* salesOrder.css hides cols 4-5 and sets widths for cols 2,3,6,7 (sales-order layout); reset for TDS */
#salesTable.tds-table > thead > tr:first-child > th,
#salesTable.tds-table > tbody > tr > td:nth-child(4),
#salesTable.tds-table > tbody > tr > td:nth-child(5) {
	display: table-cell;
	width: auto;
}
#salesTable.tds-table > tbody > tr > td {
	vertical-align: middle;
	word-wrap: break-word;
}

.CellWithComment{
  position:relative;
}

.CellComment{
  display:none;
  /* position:absolute;  */
  z-index:100;
  border:1px;
  background-color:white;
  border-style:solid;
  border-width:1px;
  border-color:black;
  padding:3px;
  color:black; 
  top:20px; 
  left:20px;
}

.CellWithComment:hover span.CellComment{
  display:block;
}


</style>
</head>

<body>

<body class="hold-transition sidebar-mini layout-fixed">
	<div class="wrapper">
		<tiles:insertAttribute name="header" />
		<tiles:insertAttribute name="sideMenu" />

		<div class="content-wrapper">
			<%-- <tiles:insertAttribute name="pageHeader" /> --%>
			<div id="salesDiv" class="card">
				<div class="card-body table-responsive p-0">
					<form:form id="salesOrderTdsForm" method="POST"
						modelAttribute="tds"
						action="${pageContext.request.contextPath}/add/tds">
						
						<input type="hidden" name="soNumber" id="soNumber">
						
						<table id="salesTable" class="table table-head-fixed table-hover tds-table">
							<colgroup>
								<col style="width:4%"><col style="width:30%"><col style="width:10%">
								<col style="width:5%"><col style="width:5%"><col style="width:9%">
								<col style="width:5%"><col style="width:6%"><col style="width:22%">
								<col style="width:4%">
							</colgroup>
							<thead id="table-header font">
								<tr>
									<th width="4%" rowspan="2" class="thStyle">Sl.No</th>
									<th width="20%" rowspan="2" class="thStyle">Description</th>
									<th width="12%" rowspan="2" class="thStyle">Model No</th>
									<th width="6%" rowspan="2" class="thStyle">PO Qty</th>
									<th width="4%" rowspan="2" class="thStyle">Unit</th>
									<th width="12%" colspan="2" style="text-align: center;">Design</th>
									<th width="6%" rowspan="2" class="thStyle">TDS</th>
									<th width="15%" rowspan="2" class="thStyle">Site Quantity (Lot No / Qty)</th>
									<th width="5%" rowspan="2" class="thStyle"></th>
								</tr>

								<tr>
									<th width="7%">Model No</th>
									<th width="5%">Qty</th>
								</tr>
							</thead>
							<tbody id="table-body">
							</tbody>
						</table>
						<div class="button-div-style" align="center" id="buttonDiv">
							<button type="submit" id="saveSalesOrderTds"
								class="btn btn-primary btn-sm btn-inline">Save</button>

							<!-- <button type="button" id="resetSalesOrderTds"
								class="btn btn-primary btn-sm btn-inline">Cancel</button> -->

						</div>
					</form:form>

				</div>

			</div>

		</div>

		<tiles:insertAttribute name="footer" />
	</div>
	<!-- ./wrapper -->

</body>

</html>