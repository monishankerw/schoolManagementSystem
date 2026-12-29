<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Something went wrong | <c:out value="${not empty school and not school.platform ? school.name : productName}"/></title>
    <link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.3/dist/css/bootstrap.min.css"
          integrity="sha384-QWTKZyjpPEjISv5WaRU9OFeRpok6YctnYmDr5pNlyT2bRjXh0JMhjY6hW+ALEwIH" crossorigin="anonymous">
    <link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/bootstrap-icons@1.11.3/font/bootstrap-icons.min.css"
          integrity="sha384-XGjxtQfXaH2tnPFa9x+ruJTuLE3Aa6LhHSWRr1XeTyhezb4abCG4ccI5AkVDxqC+" crossorigin="anonymous">
    <link rel="stylesheet" href="<c:url value='/css/app.css'/>">
    <style id="ssTheme">${branding.themeCss}</style>
</head>
<body class="d-flex align-items-center justify-content-center" style="min-height:100vh">
<div class="text-center p-4" style="max-width:520px">
    <div class="display-1 fw-bold text-primary"><i class='bi bi-exclamation-diamond'></i></div>
    <h1 class="h3 mb-3">Something went wrong</h1>
    <p class="text-secondary mb-4"><c:out value="${not empty errorMessage ? errorMessage : 'An unexpected error occurred.'}"/></p>
    <a href="<c:url value='/'/>" class="btn btn-primary"><i class="bi bi-house me-1"></i>Go to home</a>
    
</div>
</body>
</html>
