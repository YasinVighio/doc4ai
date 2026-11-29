(function ($) {
    'use strict';

    var SEARCH_DELAY_MS = 250;

    $.ajaxSetup({
        beforeSend: function (xhr) {
            var token = $('meta[name="_csrf"]').attr('content');
            var header = $('meta[name="_csrf_header"]').attr('content');
            if (token && header) {
                xhr.setRequestHeader(header, token);
            }
        }
    });

    function attachUserSearch($input) {
        var url = $input.data('user-search');
        var $hidden = $($input.data('user-target'));
        var $list = $('<div class="list-group user-suggestions"></div>').insertAfter($input);
        var timer = null;

        function showUsers(users) {
            $list.empty();
            users.forEach(function (user) {
                var $item = $('<button type="button" class="list-group-item list-group-item-action"></button>')
                    .text(user.name + ' (' + user.username + ')')
                    .on('click', function () {
                        $hidden.val(user.id);
                        $input.val(user.username);
                        $list.empty();
                    });
                $list.append($item);
            });
        }

        $input.on('input', function () {
            clearTimeout(timer);
            $hidden.val('');
            var text = $input.val().trim();
            if (text === '') {
                $list.empty();
                return;
            }
            timer = setTimeout(function () {
                $.getJSON(url, {q: text}).done(showUsers);
            }, SEARCH_DELAY_MS);
        });
    }

    $(function () {
        $('input[data-user-search]').each(function () {
            attachUserSearch($(this));
        });
    });
})(jQuery);
