@param String title
@param String version
@param String content
@param String type

<!DOCTYPE html>
<html lang="en">
<head>
<title>${title} — v${version} ${type}</title>
<style>
* {
    color: inherit;
    background-color: inherit;
    font-size: inherit;
}


html {
    margin: 20px;
}

p, ul, ol {
    max-width: 50em;
}

nav {
    padding: 1rem;
}

nav img {
    vertical-align: middle;
}

nav a {
    text-decoration: none;
    margin-right: 3rem;
}

@media print {
    nav {
        display: none
    }
}
</style>
</head>
<body>
<h1> Custom FutoIn Specs Repository </h1>
<nav>
    <a href="../../final/preview/"> Final Specs </a>
    <a href="../../draft/preview/"> Draft Specs </a>
    <a href="https://futoin.org/docs/ifaces/" target="_blank"> FutoIn Guide </a>
</nav>

$unsafe{content}

</body>
</html>
