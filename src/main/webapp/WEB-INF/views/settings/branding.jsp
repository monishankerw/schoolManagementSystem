<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="Branding & images"/>
<c:set var="activeMenu" value="settings"/>
<c:set var="pageScript" value="/js/branding.js"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>

<div class="card mb-3">
    <div class="card-header"><i class="bi bi-palette me-2"></i>Colours and footer</div>
    <div class="card-body">
        <form:form modelAttribute="themeForm" action="${pageContext.request.contextPath}/settings/branding/theme" method="post" id="themeForm"
                   data-preview-api="${pageContext.request.contextPath}/api/branding/preview">
            <div class="row g-3">
                <div class="col-6 col-md-4 col-xl-2">
                    <label class="form-label" for="primaryColor">Primary</label>
                    <div class="input-group">
                        <input type="color" class="form-control form-control-color" data-color-for="primaryColor" value="${empty themeForm.primaryColor ? '#5046e5' : themeForm.primaryColor}" aria-label="Pick: Primary">
                        <form:input path="primaryColor" cssClass="form-control" maxlength="7" placeholder="built-in"/>
                    </div>
                    <form:errors path="primaryColor" cssClass="text-danger small" element="div"/>
                </div>
                <div class="col-6 col-md-4 col-xl-2">
                    <label class="form-label" for="secondaryColor">Secondary</label>
                    <div class="input-group">
                        <input type="color" class="form-control form-control-color" data-color-for="secondaryColor" value="${empty themeForm.secondaryColor ? '#7c3aed' : themeForm.secondaryColor}" aria-label="Pick: Secondary">
                        <form:input path="secondaryColor" cssClass="form-control" maxlength="7" placeholder="built-in"/>
                    </div>
                    <form:errors path="secondaryColor" cssClass="text-danger small" element="div"/>
                </div>
                <div class="col-6 col-md-4 col-xl-2">
                    <label class="form-label" for="backgroundColor">Page background</label>
                    <div class="input-group">
                        <input type="color" class="form-control form-control-color" data-color-for="backgroundColor" value="${empty themeForm.backgroundColor ? '#f1f0fc' : themeForm.backgroundColor}" aria-label="Pick: Page background">
                        <form:input path="backgroundColor" cssClass="form-control" maxlength="7" placeholder="built-in"/>
                    </div>
                    <form:errors path="backgroundColor" cssClass="text-danger small" element="div"/>
                </div>
                <div class="col-6 col-md-4 col-xl-2">
                    <label class="form-label" for="sidebarColor">Sidebar</label>
                    <div class="input-group">
                        <input type="color" class="form-control form-control-color" data-color-for="sidebarColor" value="${empty themeForm.sidebarColor ? '#221a5e' : themeForm.sidebarColor}" aria-label="Pick: Sidebar">
                        <form:input path="sidebarColor" cssClass="form-control" maxlength="7" placeholder="built-in"/>
                    </div>
                    <form:errors path="sidebarColor" cssClass="text-danger small" element="div"/>
                </div>
                <div class="col-6 col-md-4 col-xl-2">
                    <label class="form-label" for="headerColor">Header</label>
                    <div class="input-group">
                        <input type="color" class="form-control form-control-color" data-color-for="headerColor" value="${empty themeForm.headerColor ? '#ffffff' : themeForm.headerColor}" aria-label="Pick: Header">
                        <form:input path="headerColor" cssClass="form-control" maxlength="7" placeholder="built-in"/>
                    </div>
                    <form:errors path="headerColor" cssClass="text-danger small" element="div"/>
                </div>
                <div class="col-6 col-md-4 col-xl-2">
                    <label class="form-label" for="buttonColor">Buttons</label>
                    <div class="input-group">
                        <input type="color" class="form-control form-control-color" data-color-for="buttonColor" value="${empty themeForm.buttonColor ? '#5046e5' : themeForm.buttonColor}" aria-label="Pick: Buttons">
                        <form:input path="buttonColor" cssClass="form-control" maxlength="7" placeholder="built-in"/>
                    </div>
                    <form:errors path="buttonColor" cssClass="text-danger small" element="div"/>
                </div>
                <ui:field path="footerText" label="Footer" col="col-12" maxlength="300" placeholder="Shown at the bottom of every page" help="Name, address, phone and email are part of the profile under Settings"/>
            </div>
            <div class="d-flex flex-wrap align-items-center gap-2 mt-3">
                <button class="btn btn-primary" type="submit">Save</button>
                <button class="btn btn-light" type="button" id="themeReset">Built-in colours</button>
                <span class="small text-secondary" id="themeMessage" role="status">This page shows your colours at once. Others see them after you save.</span>
            </div>
        </form:form>
    </div>
</div>

<div class="card mb-3">
    <div class="card-body d-flex flex-wrap align-items-center justify-content-between gap-3">
        <div>
            <h5 class="mb-1"><i class="bi bi-arrow-repeat me-2"></i>Automatic background change</h5>
            <div class="text-secondary small">When a page has more than one active background, it changes automatically.
                Currently: <strong><c:out value="${branding.rotationSeconds == 0 ? 'off' : branding.rotationSeconds.toString().concat(' seconds')}"/></strong></div>
        </div>
        <form method="post" action="<c:url value='/settings/branding/rotation'/>" class="d-flex gap-2 align-items-center">
            <sec:csrfInput/>
            <select name="seconds" class="form-select" aria-label="Rotation interval">
                <c:forEach var="sec" items="${[0, 5, 8, 10, 15, 30, 60]}">
                    <option value="${sec}" ${sec == branding.rotationSeconds ? 'selected' : ''}>${sec == 0 ? 'Off' : sec.toString().concat(' seconds')}</option>
                </c:forEach>
            </select>
            <button class="btn btn-primary" type="submit">Save</button>
        </form>
    </div>
</div>

<c:set var="kind" value="${terms.name().toLowerCase()}"/>
<div class="card mb-3">
    <div class="card-body d-flex flex-wrap align-items-center gap-3">
        <img src="<c:url value='/images/${kind}-3d-login.webp'/>" alt="3D school building" width="88" height="88" class="rounded-3">
        <div class="flex-grow-1">
            <h5 class="mb-1"><i class="bi bi-box me-2"></i>3D background</h5>
            <div class="text-secondary small" id="background3dMessage" role="status">Adds the 3D pictures to the sign-in page and the dashboard banner.</div>
        </div>
        <button type="button" class="btn btn-primary" id="use3dBackground" data-api="<c:url value='/api/media'/>"
                data-login="<c:url value='/images/${kind}-3d-login.webp'/>" data-dashboard="<c:url value='/images/${kind}-3d-banner.webp'/>">Use 3D background</button>
    </div>
</div>

<c:forEach var="entry" items="${imagesBySlot}">
    <c:set var="slot" value="${entry.key}"/>
    <div class="card mb-3" id="${slot}">
        <div class="card-header d-flex flex-wrap justify-content-between align-items-center gap-2">
            <span><c:out value="${slot.description}"/>
                <span class="badge text-bg-light border ms-1">${slot.multiple ? 'Multiple images, rotate' : 'Single image'}</span></span>
            <form method="post" action="<c:url value='/settings/branding/upload'/>" enctype="multipart/form-data" class="d-flex flex-wrap gap-2">
                <sec:csrfInput/>
                <input type="hidden" name="slot" value="${slot}">
                <input type="file" name="file" accept="image/png,image/jpeg,image/webp" data-preview="preview-${slot}" data-max-bytes="${slot == 'LOGO' ? 512000 : slot == 'FAVICON' ? 524288 : slot == 'STUDENT_PLACEHOLDER' ? 1048576 : 5242880}" class="form-control form-control-sm" required aria-label="Image file">
                <input type="text" name="altText" class="form-control form-control-sm" placeholder="Description (optional)" maxlength="150" aria-label="Description">
                <button class="btn btn-sm btn-primary text-nowrap" type="submit" data-loading-text="Uploading..."><i class="bi bi-upload me-1"></i>Upload</button>
            </form>
        </div>
        <div class="card-body">
            <div class="mb-3" data-preview-box hidden><img id="preview-${slot}" class="ss-media-thumb" style="max-width:280px" alt="Preview" hidden>
                <div class="small text-secondary">Preview, not uploaded yet</div></div>
            <div class="row g-3">
                <c:set var="square" value="${slot == 'LOGO' or slot == 'FAVICON' or slot == 'STUDENT_PLACEHOLDER'}"/>
                <c:if test="${empty entry.value}">
                    <div class="col-sm-6 col-lg-3">
                        <img class="ss-media-thumb ${square ? 'square' : ''}" src="<c:url value='${slot.defaultPath}'/>" alt="Default image">
                        <div class="small text-secondary mt-1"><span class="badge text-bg-success">In use</span> Built-in default</div>
                    </div>
                </c:if>
                <c:forEach var="m" items="${entry.value}">
                    <div class="col-sm-6 col-lg-3">
                        <img class="ss-media-thumb ${square ? 'square' : ''}" src="<c:url value='${m.url}'/>" alt="<c:out value='${m.altText}'/>" loading="lazy">
                        <div class="small mt-1">
                            <c:choose>
                                <c:when test="${m.active}"><span class="badge text-bg-success">In use</span></c:when>
                                <c:otherwise><span class="badge text-bg-secondary">Hidden</span></c:otherwise>
                            </c:choose>
                            <span class="text-secondary"><c:out value="${m.width}"/>&times;<c:out value="${m.height}"/> &middot; <fmt:formatNumber value="${m.sizeBytes / 1024}" maxFractionDigits="0"/> KB</span>
                        </div>
                        <div class="small text-truncate text-secondary" title="<c:out value='${m.originalName}'/>"><c:out value="${m.originalName}"/></div>
                        <div class="d-flex flex-wrap gap-1 mt-2">
                            <form method="post" action="<c:url value='/settings/branding/${m.id}/active'/>">
                                <sec:csrfInput/><input type="hidden" name="active" value="${!m.active}">
                                <button class="btn btn-sm ${m.active ? 'btn-outline-secondary' : 'btn-outline-success'}" type="submit">${m.active ? 'Hide' : 'Use'}</button>
                            </form>
                            <c:if test="${slot.multiple}">
                                <form method="post" action="<c:url value='/settings/branding/${m.id}/order'/>" class="d-flex gap-1">
                                    <sec:csrfInput/>
                                    <input type="number" name="sortOrder" value="${m.sortOrder}" min="0" max="10000" class="form-control form-control-sm" style="width:5rem" aria-label="Display order">
                                    <button class="btn btn-sm btn-light" type="submit" title="Save order"><i class="bi bi-sort-numeric-down"></i></button>
                                </form>
                            </c:if>
                            <form method="post" action="<c:url value='/settings/branding/${m.id}/delete'/>" data-confirm="Delete this image permanently?">
                                <sec:csrfInput/><button class="btn btn-sm btn-light text-danger" type="submit" title="Delete"><i class="bi bi-trash"></i></button>
                            </form>
                        </div>
                    </div>
                </c:forEach>
            </div>
            <c:if test="${not empty entry.value and slot.multiple}">
                <div class="small text-secondary mt-3">Hide every upload to fall back to the built-in image. Lower order numbers are shown first.</div>
            </c:if>
        </div>
    </div>
</c:forEach>
<p class="small text-secondary">JPG, PNG or WebP. Backgrounds: up to 5 MB, at least 800 px wide (1920&times;1080 recommended).
    Logo: up to 500 KB. Placeholder: up to 1 MB. Favicon: up to 512 KB, square.</p>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
