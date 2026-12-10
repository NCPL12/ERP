<%@ page language="java" contentType="text/html; charset=UTF-8"	pageEncoding="UTF-8"%>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core"%>

<c:url var="ROOT" value="/"></c:url>
<c:url var="RESOURCES" value="${pageContext.request.contextPath}/resources/"></c:url>
<link rel="stylesheet" href="${pageContext.request.contextPath}/resources/css/sidebar-navigation.css">
<script src="${pageContext.request.contextPath}/resources/js/sidebar-navigation.js"></script>

<!-- <link href="https://fonts.googleapis.com/css?family=Source+Sans+Pro:300,400,400i,700" rel="stylesheet"> -->


<link rel="stylesheet" href="${pageContext.request.contextPath}/resources/plugins/fontawesome-free/css/all.min.css">
<link rel="stylesheet" href="${pageContext.request.contextPath}/resources/plugins/ionicons-2.0.1/css/ionicons.min.css">
<link rel="stylesheet" href="${pageContext.request.contextPath}/resources/dist/css/adminlte.min.css">
<link rel="stylesheet" href="${pageContext.request.contextPath}/resources/css/common.css">
<link rel="stylesheet" href="${pageContext.request.contextPath}/resources/css/custom-select2.css">
<!-- Bootstrap  -->

<link type="text/css" rel="stylesheet" href="${pageContext.request.contextPath}/resources/plugins/bootstrap-slider/css/bootstrap-slider.css" />
<link type="text/css" rel="stylesheet" href="${pageContext.request.contextPath}/resources/plugins/bootstrap-switch/css/bootstrap2/bootstrap-switch.css" />
<link type="text/css" rel="stylesheet" href="${pageContext.request.contextPath}/resources/plugins/bootstrap-switch/css/bootstrap3/bootstrap-switch.css" />
<link type="text/css" rel="stylesheet" href="${pageContext.request.contextPath}/resources/plugins/datatables-bs4/css/dataTables.bootstrap4.css" />
<%-- <link type="text/css" rel="stylesheet" href="${pageContext.request.contextPath}/resources/plugins/datatables-buttons/css/buttons.bootstrap4.min.css" /> --%>
<link type="text/css" rel="stylesheet" href="${pageContext.request.contextPath}/resources/plugins/toaster/jquery.toast.css" />
<link type="text/css" rel="stylesheet" href="${pageContext.request.contextPath}/resources/plugins/jquery-ui/jquery-ui.css" />
<link type="text/css" rel="stylesheet" href="${pageContext.request.contextPath}/resources/plugins/select2/css/select2.min.css" />
<link type="text/css" rel="stylesheet" href="${pageContext.request.contextPath}/resources/plugins/select2-bootstrap4-theme/select2-bootstrap4.css" />


<script src="${pageContext.request.contextPath}/resources/plugins/jquery/jquery.min.js"></script>
<script src="${pageContext.request.contextPath}/resources/js/preventDoubleClick.js"></script>
<script src="${pageContext.request.contextPath}/resources/plugins/jquery-validation/jquery.validate.js"></script>
<script src="${pageContext.request.contextPath}/resources/plugins/jquery.custom-plugins.js"></script>
<script src="${pageContext.request.contextPath}/resources/plugins/bootstrap/js/bootstrap.bundle.min.js"></script>
<script src="${pageContext.request.contextPath}/resources/plugins/datatables/jquery.dataTables.js"></script>
<script src="${pageContext.request.contextPath}/resources/plugins/datatables-bs4/js/dataTables.bootstrap4.js"></script>
<script src="${pageContext.request.contextPath}/resources/plugins/bootbox/bootbox.min.js"></script>
<script src="${pageContext.request.contextPath}/resources/plugins/datatables-buttons/js/dataTables.buttons.min.js"></script>
<script src="${pageContext.request.contextPath}/resources/plugins/jszip/jszip.min.js"></script>
<script src="${pageContext.request.contextPath}/resources/plugins/datatables-buttons/js/buttons.html5.min.js"></script>
<script src="${pageContext.request.contextPath}/resources/plugins/datatables-buttons/js/buttons.flash.min.js"></script>
<script src="${pageContext.request.contextPath}/resources/plugins/datatables-buttons/js/buttons.colVis.min.js"></script>
<script src="${pageContext.request.contextPath}/resources/plugins/datatables-buttons/js/buttons.bootstrap4.min.js"></script>

<script src="${pageContext.request.contextPath}/resources/plugins/toaster/jquery.toast.js"></script>
<script src="${pageContext.request.contextPath}/resources/plugins/jquery-ui/jquery-ui.js"></script>
<script src="${pageContext.request.contextPath}/resources/plugins/select2/js/select2.full.min.js"></script>
<script src="${pageContext.request.contextPath}/resources/plugins/moment/moment.min.js"></script>

<script src="${pageContext.request.contextPath}/resources/dist/js/adminlte.js"></script>
<script src="${pageContext.request.contextPath}/resources/dist/js/demo.js"></script>

<%@ include file="urls_js.jsp"%>
<%@ include file="utility_js.jsp"%>

<script>
// CSRF: Spring sets an XSRF-TOKEN cookie; echo it back on every jQuery ajax call.
$.ajaxSetup({ beforeSend: function (xhr) {
  var m = document.cookie.match(/(?:^|; )XSRF-TOKEN=([^;]*)/);
  if (m) xhr.setRequestHeader('X-XSRF-TOKEN', decodeURIComponent(m[1]));
}});
</script>

<script>
// Remove the service worker left by the retired offline feature.
if ('serviceWorker' in navigator) {
  var legacyScope = new URL('${pageContext.request.contextPath}/', window.location.href).href;
  var legacyScript = new URL('${pageContext.request.contextPath}/sw.js', window.location.href).href;
  navigator.serviceWorker.getRegistration(legacyScope).then(function (registration) {
    var worker = registration && (registration.active || registration.waiting || registration.installing);
    if (!worker || registration.scope !== legacyScope || worker.scriptURL !== legacyScript) {
      return;
    }
    return registration.unregister().then(function (removed) {
      if (removed && 'caches' in window) {
        return caches.keys().then(function (names) {
          return Promise.all(names.filter(function (name) {
            return name.indexOf('ncpl-erp-offline-') === 0;
          }).map(function (name) {
            return caches.delete(name);
          }));
        });
      }
    });
  }).catch(function () {});
}
</script>

<!-- js -->




