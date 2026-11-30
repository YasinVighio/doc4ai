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

    function attachDestinationSearch($input) {
        var url = $input.data('destination-search');
        var $form = $input.closest('form');
        var $type = $form.find('select[name="destinationType"]');
        var $hidden = $form.find('input[name="destinationId"]');
        var $list = $('<div class="list-group user-suggestions"></div>').insertAfter($input);
        var timer = null;

        function validate() {
            var missing = !$input.prop('disabled') && $hidden.val() === '';
            $input[0].setCustomValidity(missing ? 'Pick a destination from the list' : '');
        }

        function applyType() {
            var isPrivate = $type.val() === 'PRIVATE';
            $input.prop('disabled', isPrivate).val('');
            $hidden.val('').prop('disabled', isPrivate);
            $list.empty();
            validate();
        }

        function search() {
            clearTimeout(timer);
            $hidden.val('');
            validate();
            var text = $input.val().trim();
            timer = setTimeout(function () {
                $.getJSON(url, {type: $type.val(), q: text}).done(function (options) {
                    $list.empty();
                    options.forEach(function (option) {
                        $('<button type="button" class="list-group-item list-group-item-action"></button>')
                            .text(option.name + ' (#' + option.id + ')')
                            .on('click', function () {
                                $hidden.val(option.id);
                                $input.val(option.name);
                                $list.empty();
                                validate();
                            })
                            .appendTo($list);
                    });
                });
            }, SEARCH_DELAY_MS);
        }

        $type.on('change', applyType);
        $input.on('input focus', search);
        $(document).on('click', function (event) {
            if (!$(event.target).closest($input.parent()).length) {
                $list.empty();
            }
        });
        applyType();
    }

    $(function () {
        $('input[data-user-search]').each(function () {
            attachUserSearch($(this));
        });
        $('input[data-destination-search]').each(function () {
            attachDestinationSearch($(this));
        });
    });
})(jQuery);
