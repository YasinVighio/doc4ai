(function ($) {
    'use strict';

    mermaid.initialize({startOnLoad: false, securityLevel: 'strict', theme: 'dark'});

    function render(markdown, $target) {
        var html = DOMPurify.sanitize(marked.parse(markdown));
        $target.html(html);

        var $diagrams = $target.find('pre > code.language-mermaid');
        $diagrams.each(function () {
            var $pre = $(this).parent();
            $pre.replaceWith($('<pre class="mermaid"></pre>').text($(this).text()));
        });
        if ($target.find('pre.mermaid').length > 0) {
            mermaid.run({nodes: $target.find('pre.mermaid').toArray()});
        }
    }

    $(function () {
        var $source = $('#source');
        if ($source.length > 0) {
            render($source.text(), $('#rendered'));
        }

        var $editor = $('textarea[data-markdown-source]');
        if ($editor.length > 0) {
            var update = function () {
                render($editor.val(), $('#preview'));
            };
            $editor.on('input', update);
            update();
        }
    });
})(jQuery);
